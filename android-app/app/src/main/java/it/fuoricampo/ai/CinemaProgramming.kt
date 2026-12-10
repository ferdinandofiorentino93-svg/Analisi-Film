package it.fuoricampo.ai

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class CinemaShowtime(
    val id:String, val filmTitle:String, val cinemaName:String, val city:String,
    val startsAtMillis:Long, val durationMinutes:Int=0, val language:String="",
    val format:String="", val soldOut:Boolean=false, val bookingUrl:String="",
    val sourceName:String
)
data class CinemaFilmInSala(
    val title:String, val genres:List<String>, val showtimes:List<CinemaShowtime>,
    val recommendationScore:Double=0.0, val recommendationReason:String=""
) {
    val nextShowtime:CinemaShowtime? get()=showtimes.minByOrNull { it.startsAtMillis }
}
data class CinemaSearchResult(
    val films:List<CinemaFilmInSala>, val sources:List<String>,
    val warnings:List<String>, val checkedDays:Int
)

/**
 * Reads publicly displayed programme feeds from UCI and The Space.
 * These are website-facing endpoints, not guaranteed commercial APIs. Each
 * connector is isolated, and public responses are cached locally for 15 minutes.
 * No personal archive, notes or preferences are sent to either cinema chain.
 */
class CinemaProgrammingRepository(context:Context) {
    private val cacheDir=File(context.applicationContext.cacheDir,"cinema-programmes").apply{mkdirs()}
    private val client=OkHttpClient.Builder()
        .callTimeout(14,TimeUnit.SECONDS).connectTimeout(4,TimeUnit.SECONDS)
        .readTimeout(8,TimeUnit.SECONDS).build()
    private val pool=Executors.newFixedThreadPool(4)
    private val genresByTitle=java.util.concurrent.ConcurrentHashMap<String,List<String>>()

    fun searchWeekly(city:String,days:Int=7):CinemaSearchResult {
        val clean=city.trim()
        require(clean.isNotBlank()){"Inserisci una città per cercare i film in sala."}
        val dates=(0 until days.coerceIn(1,7)).map{LocalDate.now(ROME).plusDays(it.toLong())}
        val warnings=mutableListOf<String>()
        val sources=mutableSetOf<String>()
        val cinemas=mutableListOf<CinemaRef>()

        val uci=runCatching{findUci(clean)}.onFailure{
            warnings+="UCI Cinemas: "+(it.message?:"catalogo non raggiungibile")
        }.getOrDefault(emptyList())
        if(uci.isNotEmpty()){cinemas+=uci;sources+="UCI Cinemas"}

        val space=runCatching{findSpace(clean)}.onFailure{
            warnings+="The Space Cinema: "+(it.message?:"catalogo non raggiungibile")
        }.getOrDefault(emptyList())
        if(space.isNotEmpty()){cinemas+=space;sources+="The Space Cinema"}

        if(cinemas.isEmpty()){
            val message=if(warnings.isEmpty())"Non risultano sale UCI o The Space nella città indicata."
                else "Nessun programma disponibile dalle fonti consultate."
            return CinemaSearchResult(emptyList(),sources.toList(),warnings+message,dates.size)
        }

        val tasks=cinemas.flatMap{cinema->dates.map{date->Callable{
            when(cinema.source){
                "uci"->uciProgramme(cinema,date)
                "space"->spaceProgramme(cinema,date)
                else->emptyList()
            }
        }}}
        val all=mutableListOf<CinemaShowtime>()
        runCatching{
            pool.invokeAll(tasks,50,TimeUnit.SECONDS).forEach{future->
                if(!future.isCancelled)runCatching{all+=future.get()}
                    .onFailure{warnings+="Una programmazione non è stata recuperata."}
            }
        }.onFailure{warnings+="La consultazione degli orari è stata interrotta."}

        val grouped=all.filter{it.startsAtMillis>System.currentTimeMillis()}
            .groupBy{norm(it.filmTitle)}.filterKeys{it.isNotBlank()}.values.mapNotNull{rows->
                val shows=rows.distinctBy{it.id}.sortedBy{it.startsAtMillis}
                val title=rows.map{it.filmTitle.trim()}.filter{it.isNotBlank()}
                    .maxByOrNull{it.length}?:return@mapNotNull null
                CinemaFilmInSala(title,genresByTitle[norm(title)].orEmpty(),shows)
            }.sortedBy{it.nextShowtime?.startsAtMillis?:Long.MAX_VALUE}
        if(grouped.isEmpty()&&warnings.isEmpty())
            warnings+="I cinema trovati non hanno pubblicato proiezioni future per i prossimi giorni."
        return CinemaSearchResult(grouped,sources.toList(),warnings.distinct(),dates.size)
    }

    private data class CinemaRef(val id:String,val name:String,val city:String,val source:String)

    private fun findUci(city:String):List<CinemaRef>{
        val root=json(get(UCI+"/theatres","uci-directory",DAY))
        val rows=array(root,"theatres","data","result")
        val key=norm(city)
        val venues=(0 until rows.length()).mapNotNull{rows.optJSONObject(it)}.take(45)
        val direct=venues.mapNotNull{row->
            val id=value(row,"slug","theatreSlug","id","theatreId")
            val name=value(row,"name","theatreName","cinemaName","fullName")
            val town=value(row,"city","town","municipality","location")
            if(id.isBlank()||name.isBlank())null
            else if(norm("$town $name $id").contains(key))CinemaRef(id,name,town.ifBlank{city},"uci")else null
        }
        if(direct.isNotEmpty())return direct.take(MAX_CINEMAS)
        val detailTasks=venues.mapNotNull{row->
            val id=value(row,"slug","theatreSlug","id","theatreId")
            val name=value(row,"name","theatreName","cinemaName","fullName")
            if(id.isBlank()||name.isBlank())null else Callable{
                val detail=json(get(UCI+"/theatres/"+path(id),"uci-detail:"+id,WEEK))
                val town=value(detail,"city","town","municipality","location")
                if(norm(town).contains(key))CinemaRef(id,name,town,"uci")else null
            }
        }
        return pool.invokeAll(detailTasks,25,TimeUnit.SECONDS)
            .mapNotNull{runCatching{it.get()}.getOrNull()}.take(MAX_CINEMAS)
    }

    private fun findSpace(city:String):List<CinemaRef>{
        val root=json(get(SPACE+"/cinemas","space-directory",DAY))
        val groups=array(root,"result","cinemas","data")
        val key=norm(city);val out=mutableListOf<CinemaRef>()
        for(i in 0 until groups.length()){
            val group=groups.optJSONObject(i)?:continue
            val nested=group.optJSONArray("cinemas")
            if(nested!=null){
                for(j in 0 until nested.length()) addSpace(nested.optJSONObject(j),key,out)
            }else addSpace(group,key,out)
        }
        return out.distinctBy{it.id}.take(MAX_CINEMAS)
    }

    private fun addSpace(row:JSONObject?,key:String,out:MutableList<CinemaRef>){
        if(row==null)return
        val id=value(row,"cinemaId","id","slug")
        val name=value(row,"fullName","cinemaName","name")
        val city=value(row,"city","town","municipality","location")
        if(id.isBlank()||name.isBlank())return
        if(norm("$city $name "+value(row,"address","fullAddress")).contains(key))
            out+=CinemaRef(id,name,city.ifBlank{name},"space")
    }

    private fun uciProgramme(cinema:CinemaRef,date:LocalDate):List<CinemaShowtime>{
        val url=UCI+"/theatres/"+path(cinema.id)+"/programming/"+date
        val root=json(get(url,"uci-show:"+cinema.id+":"+date,QUARTER_HOUR))
        val movies=array(root,"data","films","movies","result")
        val out=mutableListOf<CinemaShowtime>()
        for(i in 0 until movies.length()){
            val movie=movies.optJSONObject(i)?:continue
            val title=value(movie,"title","name","filmTitle");if(title.isBlank())continue
            val duration=duration(value(movie,"duration","runningTime","length"))
            val genres=strings(movie,"genres","genre","categories")
            if(genres.isNotEmpty())genresByTitle[norm(title)]=genres
            val screens=movie.optJSONArray("screens")?:JSONArray()
            for(j in 0 until screens.length()){
                val screen=screens.optJSONObject(j)?:continue
                val keys=screen.keys()
                while(keys.hasNext()){
                    val format=keys.next();val versions=screen.optJSONArray(format)?:continue
                    for(v in 0 until versions.length()){
                        val version=versions.optJSONObject(v)?:continue
                        val lang=value(version.optJSONObject("language")?:JSONObject(),"slug","name")
                        val perfs=version.optJSONArray("performances")?:JSONArray()
                        for(p in 0 until perfs.length()){
                            val perf=perfs.optJSONObject(p)?:continue
                            val day=value(perf,"day","date").take(10)
                            if(day.isNotBlank()&&day!=date.toString())continue
                            val time=value(perf,"actual_start_at","starts_at","startTime")
                            val start=localTime(date,time)?:continue
                            val room=value(perf,"room","screenName")
                            out+=CinemaShowtime(
                                id="uci:"+cinema.id+":"+date+":"+time+":"+title+":"+room,
                                filmTitle=title,cinemaName=cinema.name,city=cinema.city,
                                startsAtMillis=start,durationMinutes=duration,language=lang,format=format,
                                bookingUrl=absolute("https://ucicinemas.it",value(perf,"cart_link","bookingUrl")),
                                sourceName="UCI Cinemas"
                            )
                        }
                    }
                }
            }
        }
        return out
    }

    private fun spaceProgramme(cinema:CinemaRef,date:LocalDate):List<CinemaShowtime>{
        val dateQuery=date.toString()+"T00:00:00"
        val url=SPACE+"/cinemas/"+path(cinema.id)+"/films?showingDate="+
            URLEncoder.encode(dateQuery,"UTF-8")+
            "&minEmbargoLevel=3&includesSession=true&includeSessionAttributes=true"
        val root=json(get(url,"space-show:"+cinema.id+":"+date,QUARTER_HOUR))
        val films=array(root,"result","films","data");val out=mutableListOf<CinemaShowtime>()
        for(i in 0 until films.length()){
            val film=films.optJSONObject(i)?:continue
            val title=value(film,"filmTitle","title","name");if(title.isBlank())continue
            val duration=film.optInt("runningTime",film.optInt("length",0))
            val genres=strings(film,"genres","genre","categories")
            if(genres.isNotEmpty())genresByTitle[norm(title)]=genres
            val groups=film.optJSONArray("showingGroups")?:JSONArray()
            for(g in 0 until groups.length()){
                val sessions=groups.optJSONObject(g)?.optJSONArray("sessions")?:continue
                for(s in 0 until sessions.length()){
                    val session=sessions.optJSONObject(s)?:continue
                    val raw=value(session,"startTime","startsAt","starts_at")
                    val start=parseDateTime(raw,date)?:continue
                    val sessionDate=LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(start),ROME).toLocalDate()
                    if(sessionDate!=date)continue
                    var language="";var format=""
                    val attrs=session.optJSONArray("attributes")?:JSONArray()
                    for(a in 0 until attrs.length()){
                        val attr=attrs.optJSONObject(a)?:continue
                        val kind=value(attr,"attributeType","type").lowercase()
                        val text=value(attr,"displayName","name","value")
                        if(kind.contains("language"))language=text
                        if(kind.contains("session")||kind.contains("format"))format=text
                    }
                    val room=value(session,"screenName","room")
                    out+=CinemaShowtime(
                        id="space:"+cinema.id+":"+date+":"+raw+":"+title+":"+room,
                        filmTitle=title,cinemaName=cinema.name,city=cinema.city,
                        startsAtMillis=start,durationMinutes=duration,language=language,format=format,
                        soldOut=session.optBoolean("isSoldOut",false),
                        bookingUrl=absolute("https://www.thespacecinema.it",value(session,"bookingUrl","cartLink")),
                        sourceName="The Space Cinema"
                    )
                }
            }
        }
        return out
    }

    fun genresFor(title:String):List<String> = genresByTitle[norm(title)].orEmpty()

    private fun get(url:String,key:String,ttl:Long):String{
        cacheRead(key,ttl)?.let{return it}
        val request=Request.Builder().url(url).header("Accept","application/json")
            .header("User-Agent","Mozilla/5.0 (Linux; Android) Alfred/0.13.8")
            .apply{
                if(url.startsWith(UCI))header("Referer","https://ucicinemas.it/")
                if(url.startsWith(SPACE))header("Referer","https://www.thespacecinema.it/")
            }.build()
        return client.newCall(request).execute().use{response->
            if(!response.isSuccessful)throw java.io.IOException("Fonte cinema non disponibile (HTTP "+response.code+").")
            response.body?.string().orEmpty().also{cacheWrite(key,it)}
        }
    }

    private fun cacheRead(key:String,ttl:Long):String?{
        val file=cacheFile(key)?:return null
        if(!file.isFile||file.length()>MAX_ENTRY)return null
        return runCatching{
            val text=file.readText(Charsets.UTF_8);val split=text.indexOf('\n')
            if(split<=0)return null
            val saved=text.substring(0,split).toLongOrNull()?:return null
            if(System.currentTimeMillis()-saved>ttl)return null
            text.substring(split+1)
        }.getOrNull()
    }

    private fun cacheWrite(key:String,body:String){
        if(body.isBlank()||body.length>MAX_ENTRY)return
        val file=cacheFile(key)?:return
        runCatching{
            file.writeText(System.currentTimeMillis().toString()+"\n"+body,Charsets.UTF_8)
            val files=cacheDir.listFiles()?.filter{it.isFile}?.sortedBy{it.lastModified()}?:return@runCatching
            var bytes=files.sumOf{it.length()};var remaining=files
            while(remaining.isNotEmpty()&&(remaining.size>MAX_FILES||bytes>MAX_CACHE)){
                val oldest=remaining.first();bytes-=oldest.length();oldest.delete();remaining=remaining.drop(1)
            }
        }
    }

    private fun cacheFile(key:String):File?{
        if(!cacheDir.exists()&&!cacheDir.mkdirs())return null
        val hash=MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it)}
        return File(cacheDir,hash+".json")
    }

    private fun json(raw:String):JSONObject=try{JSONObject(raw)}catch(_:Exception){JSONObject().put("_array",JSONArray(raw))}
    private fun array(root:JSONObject,vararg names:String):JSONArray{
        root.optJSONArray("_array")?.let{return it}
        names.forEach{name->root.optJSONArray(name)?.let{return it}}
        return JSONArray()
    }
    private fun value(obj:JSONObject,vararg names:String):String{
        names.forEach{name->when(val v=obj.opt(name)){
            is String->if(v.isNotBlank())return v
            is Number->return v.toString()
            is JSONObject->{val nested=value(v,"value","name","displayName","slug");if(nested.isNotBlank())return nested}
        }}
        return ""
    }
    private fun strings(obj:JSONObject,vararg names:String):List<String>{
        names.forEach{name->when(val v=obj.opt(name)){
            is JSONArray->return (0 until v.length()).mapNotNull{i->when(val x=v.opt(i)){
                is String->x.takeIf{it.isNotBlank()}
                is JSONObject->value(x,"name","title","displayName").takeIf{it.isNotBlank()}
                else->null
            }}
            is String->if(v.isNotBlank())return listOf(v)
            is JSONObject->value(v,"name","title","displayName").takeIf{it.isNotBlank()}?.let{return listOf(it)}
        }}
        return emptyList()
    }
    private fun duration(raw:String):Int{
        raw.toIntOrNull()?.let{return it.coerceIn(0,600)}
        val parts=raw.split(":")
        return if(parts.size==2)(parts[0].toIntOrNull()?:0)*60+(parts[1].toIntOrNull()?:0) else 0
    }
    private fun localTime(date:LocalDate,raw:String):Long?{
        val time=runCatching{LocalTime.parse(raw.take(8))}.getOrNull()?:return null
        return date.atTime(time).atZone(ROME).toInstant().toEpochMilli()
    }
    private fun parseDateTime(raw:String,date:LocalDate):Long?{
        if(raw.isBlank())return null
        runCatching{java.time.Instant.parse(raw)}.getOrNull()?.let{return it.toEpochMilli()}
        runCatching{java.time.OffsetDateTime.parse(raw).toInstant()}.getOrNull()?.let{return it.toEpochMilli()}
        runCatching{LocalDateTime.parse(raw).atZone(ROME).toInstant()}.getOrNull()?.let{return it.toEpochMilli()}
        return localTime(date,raw)
    }
    private fun absolute(base:String,path:String):String=when{
        path.isBlank()->""
        path.startsWith("http://")||path.startsWith("https://")->path
        else->base.trimEnd('/')+"/"+path.trimStart('/')
    }
    private fun path(value:String)=URLEncoder.encode(value,"UTF-8").replace("+","%20")
    private fun norm(value:String):String{
        val plain=java.text.Normalizer.normalize(value.lowercase(Locale.ITALY),java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"),"")
        return plain.replace(Regex("[^a-z0-9]"),"")
    }

    companion object{
        private const val UCI="https://myuci---uci-backend-production-nfluwp7wga-oc.a.run.app/api"
        private const val SPACE="https://www.thespacecinema.it/api/microservice/showings"
        private const val MAX_CINEMAS=6
        private const val MAX_ENTRY=1_500_000L
        private const val MAX_CACHE=12L*1024L*1024L
        private const val MAX_FILES=80
        private val ROME=ZoneId.of("Europe/Rome")
        private val DAY=TimeUnit.HOURS.toMillis(24)
        private val WEEK=TimeUnit.DAYS.toMillis(14)
        private val QUARTER_HOUR=TimeUnit.MINUTES.toMillis(15)
    }
}
