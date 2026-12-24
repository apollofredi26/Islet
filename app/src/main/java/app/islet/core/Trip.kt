package app.islet.core

import androidx.annotation.StringRes
import app.islet.R

enum class TravelMode { Unknown, Drive, Walk, Bike, Transit, Ride }

enum class LineKind(val color: Int, @param:StringRes val label: Int) {
    Subway(0xFF2F7BFF.toInt(), R.string.line_subway),
    Suburban(0xFF2FB457.toInt(), R.string.line_suburban),
    Regional(0xFFFF5147.toInt(), R.string.line_regional),
    LongDistance(0xFFE8455A.toInt(), R.string.line_long_distance),
    Tram(0xFFFF6A3D.toInt(), R.string.line_tram),
    Bus(0xFFA65BFF.toInt(), R.string.line_bus),
    Ferry(0xFF2CC4E8.toInt(), R.string.line_ferry),
    Train(0xFF5B8CFF.toInt(), R.string.line_train),
}

enum class StopAction { None, Board, Exit, Transfer }

/** Everything about a journey that could be read from a notification. Whatever is missing stays null. */
data class Trip(
    val mode: TravelMode = TravelMode.Unknown,
    val line: String? = null,
    val kind: LineKind? = null,
    val direction: String? = null,
    /** Name of the stop to get on, off or change at. */
    val stop: String? = null,
    val action: StopAction = StopAction.None,
    val stopsLeft: Int? = null,
    /** "14:05" */
    val departure: String? = null,
    /** Minutes until departure or pick-up. */
    val departsIn: Int? = null,
    val platform: String? = null,
    /** Minutes late. */
    val delay: Int? = null,
    /** Minutes to the destination. */
    val minutes: Int? = null,
    val arrival: String? = null,
    /** Metres to the destination. */
    val meters: Float? = null,
    /** 0..1 along the way, with the stops the app marked on it. */
    val progress: Float? = null,
    val marks: List<Float> = emptyList(),
    val plate: String? = null,
    /** Whether the app counts in miles, null if it names no distance. */
    val imperial: Boolean? = null,
)

/** Finds the facts of a journey in the texts of a notification, in German, English, French and Chinese. */
object TripParser {
    private val RIDE_PACKAGES = setOf("com.ubercab", "ee.mtakso.client", "taxi.android.client", "me.lyft.android", "com.moia.user", "com.careem.acma", "com.grabtaxi.passenger", "com.sdu.didi.psnger", "com.didiglobal.passenger", "com.freenow.passenger")
    private val TRANSIT_PACKAGES = setOf(
        "de.hafas.android.db", "de.eos.uptrade.android.fahrinfo.berlin", "de.swm.mvgfahrinfo.muenchen", "com.citymapper.app.release",
        "com.thetransitapp.droid", "com.tranzmate", "de.flixbus.app", "at.oebb.ts", "at.wienerlinien.wienmobillab", "ch.sbb.mobile.android.b2c", "uk.gov.tfl.tflgo", "com.MobileTicket", "com.hafas.android.vbb", "de.hafas.android.rmv",
        "com.vsct.vsc.mobile.horaireetresa.android", "com.fabernovel.ratp", "com.applidium.vianavigo",
    )

    fun isRide(packageName: String) = packageName in RIDE_PACKAGES
    fun isTransit(packageName: String) = packageName in TRANSIT_PACKAGES

    private const val END = "(?![\\p{L}\\d])"
    private const val START = "(?<![\\p{L}\\d])"
    private const val CLOCK = "(\\d{1,2}:\\d{2}(?:\\s?[AaPp]\\.?[Mm](?:\\.|(?![\\p{L}])))?)"
    private val I = RegexOption.IGNORE_CASE

    private val LINE = Regex("$START(ICE|IC|EC|ECE|RJX|RJ|FLX|IRE|MEX|RE|RB|STR|Tram|Straßenbahn|Bus|Metrobus|U|S|M|X|N)[ \\u00A0]?(\\d{1,4}[A-Za-z]?)$END")
    private val NAMED_LINE = Regex("$START(?:Linie|Line)\\s+([A-Z]?\\d{0,3}[A-Z]?)$END")
    /** "Q train", "Red Line", "Victoria line": the name stands in front. */
    private val LINE_BEFORE = Regex("$START((?-i:[A-Z0-9])) train$END|$START((?-i:[A-Z])[\\p{L}&]+(?: (?:&|and) (?-i:[A-Z])[\\p{L}]+)?) line$END", I)
    private val STREETCAR = Regex("$START(?:streetcar|tram|tramway|light rail)$END", I)
    private val TUBE = Regex("$START(?:subway|underground|tube|metro)$END", I)
    private val DIRECTION = Regex("(?:$START(?:Richtung|towards?|in Richtung|toward|bound for)\\s+|[→➔➜►]\\s*)([^·•|\\n,;(]+)", I)
    private val PLATFORM = Regex("$START(?:Gleis|Gl\\.|Bahnsteig|Bussteig|Steig|Kante|Platform|Plat\\.|Track|Bay|Stand|Gate)\\s*([A-Z]?\\d{1,3}[a-zA-Z]?(?:\\s?[-–]\\s?\\w{1,3})?|[A-H])$END", I)
    private val STOPS = Regex("$START(\\d{1,3})\\s+(?:weitere\\s+)?(?:Haltestellen?|Stationen?|Halte|Stopps?|(?:more\\s+)?(?:stops?|stations?))$END", I)
    private val NEXT_STOP = Regex("$START(?:nächste[rn]?\\s+(?:Halt|Haltestelle|Station|Stopp)|next\\s+stop)$END", I)
    private val EXIT = Regex("$START(?:aussteigen|ausstieg|get\\s+off|exit|alight)$END(?:\\s+(?:in|an|am|bei|at|der|the|Haltestelle|Station))*\\s*:?\\s*([^·•|\\n,;(]*)", I)
    private val EXIT_SPLIT = Regex("$START(?:steig(?:e|en Sie)?)\\s+(?:an|in|am|bei)?\\s*(?:der\\s+)?(?:Haltestelle\\s+|Station\\s+)?([^·•|\\n,;(]+?)\\s+aus$END", I)
    private val TRANSFER = Regex("$START(?:umsteigen|umstieg|transfer|change)$END(?:\\s+(?:in|an|am|bei|at|der|the))*\\s*:?\\s*([^·•|\\n,;(]*)", I)
    private val BOARD = Regex("$START(?:einsteigen|einstieg|board|abfahrt(?:\\s+ab)?|departs?\\s+from)$END(?:\\s+(?:in|an|am|bei|at|von|from))*\\s*:?\\s*([^·•|\\n,;(\\d]*)", I)
    private val ARRIVAL = Regex("(?:$START(?:Ankunft|an|arrive[sd]?|arrival|ETA)$END\\s*(?:um|at|by|:|ca\\.)*\\s*$CLOCK)|(?:$CLOCK ?(?:Uhr)? ?(?:Ankunft|ETA|arrival)$END(?! ?(?:um |at |: ?)?\\d))", I)
    private val DEPARTURE = Regex("$START(?:Abfahrt|ab|departs?|departure|leaves|fährt)$END\\s*(?:um|at|:)*\\s*$CLOCK", I)
    private val ANY_CLOCK = Regex("(?<![\\d:])$CLOCK(?![\\d:])")
    private val DEPARTS_IN = Regex("$START(?:in|noch|leaves in|departs in)\\s+(\\d{1,3})\\s*(?:min|minuten?|mins|minutes?)$END", I)
    private val DURATION = Regex("(?:(\\d{1,2})\\s*(?:h|hr|std\\.?|Stunden?|heures?)\\s*(?:et\\s+)?)?(\\d{1,3})\\s*(?:min|minuten?|mins|minutes?)$END", I)
    private val HOURS = Regex("(?<!\\d)(\\d{1,2})\\s*(?:h|std\\.?|Stunden?|heures?)$END(?!\\s*\\d)", I)
    private val DELAY = Regex("(?<![\\d:])\\+\\s?(\\d{1,3})(?![\\d:])|(\\d{1,3})\\s*(?:min|minuten?|mins|minutes?)\\.?\\s+(?:später|verspätet|verspätung|late|delay(?:ed)?)$END", I)
    private val PLATE = Regex("$START[A-ZÄÖÜ]{1,3}[-–· ][A-Z]{1,2}[ -]?\\d{1,4}[EH]?$END")
    private val WALK = Regex("$START(?:zu Fuß|Fußweg|Fußgänger|gehen|gehe|laufen|laufe|walk|walking|on foot)$END", I)
    private val BIKE = Regex("$START(?:Fahrrad|Radweg|Radfahren|bike|bicycle|cycling)$END", I)
    private val DRIVE = Regex("$START(?:Autobahn|Ausfahrt|Anschlussstelle|Schnellstraße|Stau|motorway|highway|freeway|traffic|toll)$END|$START[AB]\\s?\\d{1,3}$END")
    private val STATION_WORDS = Regex("$START(?:Haltestelle|Haltestellen|Bahnhof|Gleis|Bahnsteig|U-Bahn|S-Bahn|Straßenbahn|Fahrplan|platform|subway|train station|bus stop|tube|underground|streetcar)$END", I)

    // ---- Chinese: no spaces between the words, simplified and traditional side by side -------
    private const val NAME = "([\\p{IsHan}A-Za-z0-9·（）]{2,14}?)"
    private val ZH = Regex("\\p{IsHan}")
    private val ZH_LINE = Regex("(\\d{1,3}\\s?[号號][线線])|([\\p{IsHan}]{1,5}[线線])(?=[\\s·,，往开開(（]|$)|(?<!\\d)(\\d{1,4})\\s?(?:路|路公交|路公車|[号號]公[车車])|([GDCZTK]\\d{1,4})(?!\\d)")
    private val ZH_BUS = Regex("公交|公[车車]|巴士|\\d路|客[运運]")
    private val ZH_TRAIN = Regex("高[铁鐵]|动车|火[车車]|列[车車]|台鐵|臺鐵|自[强強]|莒光")
    private val ZH_TRAM = Regex("[电電][车車]|[轻輕][轨軌]")
    private val ZH_DIRECTION = Regex("(?:开往|開往|往)\\s?$NAME(?:方向|$|[\\s·,，。|\\n])|([\\p{IsHan}]{2,10})方向")
    private val ZH_PLATFORM = Regex("([A-Z]?\\d{1,3}[A-Z]?)\\s?(?:[号號]?站台|[号號]?月[台臺])|(?:站台|月[台臺])\\s?([A-Z]?\\d{1,3}[A-Z]?)")
    private val ZH_STOPS = Regex("(\\d{1,3})\\s?[个個]?站(?![台臺])")
    private val ZH_NEXT = Regex("下一站|下[个個]站|即将到站|即將到站")
    private val ZH_EXIT = Regex("在\\s?${NAME}站?\\s?下[车車]|下[车車](?:站)?\\s?[:：]\\s?$NAME(?:$|[\\s·,，。|\\n])")
    private val ZH_TRANSFER = Regex("在\\s?${NAME}站?\\s?(?:换乘|換乘|转乘|轉乘)|(?:换乘|換乘|转乘|轉乘)(?:站)?\\s?[:：]\\s?$NAME(?:$|[\\s·,，。|\\n])")
    private val ZH_BOARD = Regex("在\\s?${NAME}站?\\s?(?:上[车車]|乘[车車]|搭[车車乘])|上[车車](?:站)?\\s?[:：]\\s?$NAME(?:$|[\\s·,，。|\\n])")
    private val ZH_ARRIVAL = Regex("$CLOCK\\s?(?:左右)?(?:到达|到達|抵达|抵達|到站)|(?:到达|到達|抵达|抵達|预计|預計)(?:时间|時間)?\\s?[:：]?\\s?$CLOCK")
    private val ZH_DEPARTURE = Regex("$CLOCK\\s?(?:出发|出發|发车|發車|开车|開車|开出|開出)|(?:出发|出發|发车|發車)(?:时间|時間)?\\s?[:：]?\\s?$CLOCK")
    private val ZH_DEPARTS_IN = Regex("(\\d{1,3})\\s?分[钟鐘]?[后後内內]")
    private val ZH_DURATION = Regex("(?:(\\d{1,2})\\s?[个個]?小[时時]\\s?)?(\\d{1,3})\\s?分[钟鐘]?")
    private val ZH_HOURS = Regex("(\\d{1,2})\\s?[个個]?小[时時](?!\\s?\\d)")
    private val ZH_DELAY = Regex("(?:晚点|誤點|误点|延误|延誤)\\s?(\\d{1,3})\\s?分[钟鐘]?")
    private val ZH_PLATE = Regex("[\\p{IsHan}][A-Z][·• ]?[A-Z0-9]{5,6}(?![A-Z0-9])|(?<![A-Z0-9])[A-Z]{3}-\\d{4}(?!\\d)")
    private val ZH_WALK = Regex("步行|走路")
    private val ZH_BIKE = Regex("骑行|騎行|自行[车車]|[单單][车車]")
    private val ZH_DRIVE = Regex("高速|快速路|匝道|收[费費]|出口|[驾駕][车車]|[开開][车車]前往|拥堵|壅塞")
    private val ZH_STATION = Regex("地[铁鐵]|捷運|公交|公[车車]站|火[车車]站|月[台臺]|站台|乘[车車]")

    // ---- French ----------------------------------------------------------------------------
    /** A name up to the next separator, without "in 3 stops" behind it. */
    private const val FR_NAME = "([^·•|\\n,;(]+?)(?=\\s+dans\\s+\\d|\\s*(?:[·•|\\n,;(]|$))"
    private const val FR_AT = "\\s*(?::|à\\s+(?:l['’]arrêt|la\\s+station|la\\s+gare)|en\\s+gare\\s+de|à(?!\\s+bord)|au|aux)\\s*(?::\\s*)?"
    private val FR = Regex("$START(?:vers|direction|arrêts?|ligne|métro|RER|TER|TGV|quai|voie|descen(?:dez|dre|te)|montez|changez|correspondance|départ|arrivée|retard|à pied|sortie|prenez|prendre|continuez|continuer|tournez|sur)$END", I)
    private val FR_LINE = Regex("$START(RER|Transilien|TER|TGV(?: INOUI)?|OUIGO|Intercités|Métro|Tramway|Tram|Bus|Noctilien|Ligne)(?:\\s+ligne)?\\s+((?-i:[A-Z])?\\d{1,5}(?-i:[a-zA-Z])?|(?-i:[A-Z]))$END", I)
    private val FR_TRAM = Regex("$START(T\\d{1,2}[ab]?)$END")
    private val FR_METRO = Regex("$START(?:métro|station)$END", I)
    /** "sur N20", "rejoindre la D906": a road, although N 20 would be a night bus elsewhere. */
    private val FR_ROAD = Regex("$START(?:sur|par|prendre|prenez|rejoindre|rejoignez|suivre|suivez|continuer|continuez)\\s+(?:(?:la|l|sur)['’\\s]\\s*)*(?-i:[ADNEM])\\s?\\d{1,4}$END", I)
    private val FR_DIRECTION = Regex("$START(?:en direction de|direction|à destination de|vers)\\s+(?:l['’]arrêt\\s+)?$FR_NAME", I)
    private val FR_PLATFORM = Regex("$START(?:voie|quai|porte|plate-forme)\\s+(\\d{1,3}(?-i:[a-zA-Z])?|(?-i:[A-Z])\\d{0,2})(?!['’\\p{L}\\d])", I)
    private val FR_STOPS = Regex("(?<!\\d)(\\d{1,3})\\s+(?:autres?\\s+)?arrêts?$END", I)
    private val FR_NEXT = Regex("$START(?:prochain arrêt|prochaine station|prochaine gare|arrêt suivant|station suivante)$END", I)
    private val FR_EXIT = Regex("$START(?:descendez|descendre|descente|sortez)$FR_AT$FR_NAME", I)
    private val FR_TRANSFER = Regex("$START(?:changez|changer|changement|correspondance)$FR_AT$FR_NAME", I)
    private val FR_BOARD = Regex("$START(?:(?:montez|monter|montée|embarquement|embarquez)$FR_AT|départ\\s+(?:de|du|depuis)\\s+|prenez\\s+la\\s+ligne\\s+[^·•|\\n,;(]{1,24}?\\s+à\\s+)$FR_NAME", I)
    private val FR_ARRIVAL = Regex("$START(?:arrivée|arrive|arriverez|arr\\.)\\s*(?:prévue|estimée)?\\s*(?:à|vers|:)?\\s*$CLOCK|$CLOCK ?(?:à l['’])?arrivée$END(?! ?(?:à |vers |: ?)?\\d)", I)
    private val FR_DEPARTURE = Regex("$START(?:départ|part|dép\\.)\\s*(?:prévu)?\\s*(?:à|:)?\\s*$CLOCK", I)
    private val FR_DEPARTS_IN = Regex("$START(?:dans|d['’]ici)\\s+(\\d{1,3})\\s*(?:min|mins|minutes?)$END", I)
    private val FR_DELAY = Regex("$START(?:retard(?:é|ée)?)\\s*(?:de|:)?\\s*\\(?(\\d{1,3})\\s*min|(\\d{1,3})\\s*(?:min|minutes?)\\s+(?:de|en)\\s+retard$END", I)
    private val FR_PLATE = Regex("$START[A-Z]{2}[-– ]\\d{3}[-– ][A-Z]{2}$END")
    private val FR_WALK = Regex("$START(?:à pied|marche|marcher|marchez|piétons?)$END", I)
    private val FR_BIKE = Regex("$START(?:vélo|piste cyclable)$END", I)
    private val FR_DRIVE = Regex("$START(?:autoroute|péage|bouchons?|embouteillages?|périphérique|rocade|bretelle|prenez la sortie|prendre la sortie)$END", I)
    /** Not "gare" and "quai": many streets are called that. */
    private val FR_STATION = Regex("$START(?:métro|RER|TER|TGV|tramway|correspondance|gare routière|prochain arrêt|prochaine station)$END", I)
    /** "14h26" after a word that makes it a time and not a duration. */
    private val FR_CLOCK = Regex("(?<=(?:à|vers|départ|arrivée|dép\\.|arr\\.)\\s)(\\d{1,2})\\s?h\\s?(\\d{2})(?!\\d)(?!\\s*min)", I)

    /** First group that caught something. */
    private fun MatchResult?.first(): String? = this?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }

    /** [texts] from the most to the least important one. */
    fun parse(packageName: String, texts: List<String>, progress: Float? = null, marks: List<Float> = emptyList()): Trip {
        val lines = texts.map { it.replace('\u00A0', ' ').replace('\u202F', ' ').trim() }.filter { it.isNotEmpty() }.distinct().map { FR_CLOCK.replace(it, "$1:$2") }
        val all = lines.joinToString("\n")
        val chinese = ZH.containsMatchIn(all)
        val french = !chinese && FR.containsMatchIn(all)
        val road = !chinese && FR_ROAD.containsMatchIn(all)
        val own = if (french) FR_LINE.find(all) else null
        val hit = if (own != null || road) null else LINE.find(all)
        val named = if (hit != null) null else if (own != null) frenchName(own) else if (french) FR_TRAM.find(all)?.value else if (chinese) ZH_LINE.find(all)?.first()?.replace(" ", "")
        else LINE_BEFORE.find(all)?.first()?.takeUnless { it.lowercase() in NOT_A_LINE } ?: NAMED_LINE.find(all)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }?.let { if (it.first().isDigit() && "Line" in all) "Line $it" else it }
        val kind = when {
            // The M stands for trams in Berlin and for the metro in Paris.
            french && hit?.groupValues?.get(1) == "M" -> LineKind.Subway
            hit != null -> kindOf(hit.groupValues[1])
            own != null -> frenchKind(own.groupValues[1], all)
            french && named != null -> LineKind.Tram
            chinese -> when {
                named != null && named[0] in "GDCZTK" && named.length > 1 || ZH_TRAIN.containsMatchIn(all) -> LineKind.LongDistance
                ZH_TRAM.containsMatchIn(all) -> LineKind.Tram
                ZH_BUS.containsMatchIn(all) || named != null && named.all { it.isDigit() } -> LineKind.Bus
                named != null || "捷運" in all || Regex("地[铁鐵]").containsMatchIn(all) -> LineKind.Subway
                else -> null
            }
            STREETCAR.containsMatchIn(all) -> LineKind.Tram
            named != null && LINE_BEFORE.containsMatchIn(all) || TUBE.containsMatchIn(all) || french && FR_METRO.containsMatchIn(all) -> LineKind.Subway
            else -> null
        }
        val line = hit?.let { nameOf(it.groupValues[1], it.groupValues[2]) } ?: named

        val exit = (EXIT_SPLIT.find(all) ?: EXIT.find(all))?.groupValues?.get(1) ?: FR_EXIT.find(all).first() ?: ZH_EXIT.find(all).first()
        val transfer = TRANSFER.find(all)?.groupValues?.get(1) ?: FR_TRANSFER.find(all).first() ?: ZH_TRANSFER.find(all).first()
        val board = BOARD.find(all)?.groupValues?.get(1) ?: FR_BOARD.find(all).first() ?: ZH_BOARD.find(all).first()
        val stops = STOPS.find(all)?.groupValues?.get(1)?.toIntOrNull() ?: FR_STOPS.find(all)?.groupValues?.get(1)?.toIntOrNull() ?: ZH_STOPS.find(all)?.groupValues?.get(1)?.toIntOrNull()
            ?: if (NEXT_STOP.containsMatchIn(all) || FR_NEXT.containsMatchIn(all) || ZH_NEXT.containsMatchIn(all)) 1 else null
        val transit = isTransit(packageName) || line != null || stops != null || STATION_WORDS.containsMatchIn(all) || french && FR_STATION.containsMatchIn(all) || ZH_STATION.containsMatchIn(all)

        val minutes = remaining(lines)
        val total = lines.drop(1).mapNotNull(Directions::meters).maxOrNull()
        val mode = when {
            isRide(packageName) -> TravelMode.Ride
            transit -> TravelMode.Transit
            WALK.containsMatchIn(all) || FR_WALK.containsMatchIn(all) || ZH_WALK.containsMatchIn(all) -> TravelMode.Walk
            BIKE.containsMatchIn(all) || FR_BIKE.containsMatchIn(all) || ZH_BIKE.containsMatchIn(all) -> TravelMode.Bike
            road || DRIVE.containsMatchIn(all) || FR_DRIVE.containsMatchIn(all) || ZH_DRIVE.containsMatchIn(all) -> TravelMode.Drive
            else -> byPace(total, minutes)
        }
        val (action, stop) = when {
            mode != TravelMode.Transit -> StopAction.None to null
            exit != null -> StopAction.Exit to exit
            transfer != null -> StopAction.Transfer to transfer
            board != null -> StopAction.Board to board
            else -> StopAction.None to null
        }

        var arrival = ARRIVAL.find(all).first() ?: FR_ARRIVAL.find(all).first() ?: ZH_ARRIVAL.find(all).first()
        var departure = DEPARTURE.find(all).first() ?: FR_DEPARTURE.find(all).first() ?: ZH_DEPARTURE.find(all).first()
        val clocks = ANY_CLOCK.findAll(all).map { it.groupValues[1] }.distinct().toList().filter { it != arrival && it != departure }
        if (mode == TravelMode.Transit) {
            if (departure == null && clocks.isNotEmpty() && (arrival != null || clocks.size > 1)) departure = clocks.first()
            if (arrival == null) arrival = clocks.lastOrNull { it != departure }
        } else if (arrival == null) arrival = clocks.lastOrNull()

        return Trip(
            mode = mode,
            line = if (mode == TravelMode.Transit) line else null,
            kind = if (mode == TravelMode.Transit) kind ?: LineKind.Train else null,
            direction = (DIRECTION.find(all).first() ?: (if (french && mode == TravelMode.Transit) FR_DIRECTION.find(all).first() else null) ?: ZH_DIRECTION.find(all).first())?.tidy(),
            stop = stop?.tidy(),
            action = action,
            stopsLeft = if (mode == TravelMode.Transit) stops else null,
            departure = if (mode == TravelMode.Transit) departure else null,
            departsIn = (DEPARTS_IN.find(all).first() ?: FR_DEPARTS_IN.find(all).first() ?: ZH_DEPARTS_IN.find(all).first())?.toIntOrNull(),
            platform = if (mode == TravelMode.Transit) (PLATFORM.find(all).first() ?: FR_PLATFORM.find(all).first() ?: ZH_PLATFORM.find(all).first())?.tidy() else null,
            delay = (DELAY.find(all).first() ?: FR_DELAY.find(all).first() ?: ZH_DELAY.find(all).first())?.toIntOrNull()?.takeIf { it > 0 && mode == TravelMode.Transit },
            minutes = minutes,
            arrival = arrival,
            meters = total,
            progress = progress,
            marks = marks,
            plate = if (mode == TravelMode.Ride) (PLATE.find(all) ?: FR_PLATE.find(all) ?: ZH_PLATE.find(all))?.value else null,
            imperial = lines.firstNotNullOfOrNull(Directions::imperial),
        )
    }

    /** Average speed of the rest of the way tells walking from driving. */
    private fun byPace(meters: Float?, minutes: Int?): TravelMode {
        if (meters == null || minutes == null || minutes < 1) return TravelMode.Unknown
        val speed = meters / (minutes * 60f)
        return when {
            speed < 2.1f -> TravelMode.Walk
            speed < 4.6f -> TravelMode.Unknown // a bicycle, or a car in a jam
            else -> TravelMode.Drive
        }
    }

    /** Duration of the rest of the way – not the "in 4 min" of a departure. */
    private fun remaining(lines: List<String>): Int? {
        for (l in lines.reversed()) {
            val clean = listOf(DEPARTS_IN, DELAY, FR_DEPARTS_IN, FR_DELAY, ZH_DEPARTS_IN, ZH_DELAY).fold(l) { t, r -> r.replace(t, " ") }
            (DURATION.find(clean) ?: ZH_DURATION.find(clean))?.let { m -> return (m.groupValues[1].toIntOrNull() ?: 0) * 60 + (m.groupValues[2].toIntOrNull() ?: 0) }
            (HOURS.find(clean) ?: ZH_HOURS.find(clean))?.let { m -> return m.groupValues[1].toInt() * 60 }
        }
        return null
    }

    private val NOT_A_LINE = setOf("the", "this", "next", "on", "your", "bus", "train", "finish", "straight")

    private fun frenchKind(word: String, all: String) = when (word.lowercase().substringBefore(' ')) {
        "rer", "transilien" -> LineKind.Suburban
        "ter" -> LineKind.Regional
        "tgv", "ouigo", "intercités" -> LineKind.LongDistance
        "métro" -> LineKind.Subway
        "tram", "tramway" -> LineKind.Tram
        "bus", "noctilien" -> LineKind.Bus
        else -> when { // only "ligne 4"
            FR_METRO.containsMatchIn(all) -> LineKind.Subway
            STREETCAR.containsMatchIn(all) -> LineKind.Tram
            Regex("$START(?:RER|Transilien)$END").containsMatchIn(all) -> LineKind.Suburban
            Regex("${START}bus$END", I).containsMatchIn(all) -> LineKind.Bus
            else -> null
        }
    }

    private fun frenchName(hit: MatchResult): String {
        val (word, number) = hit.destructured
        return when (word.lowercase().substringBefore(' ')) {
            "métro" -> if (number.first().isDigit()) "M$number" else number
            "rer", "ter", "tgv", "ouigo" -> "${word.uppercase().substringBefore(' ')} $number"
            else -> number
        }
    }

    private fun kindOf(prefix: String) = when (prefix) {
        "U" -> LineKind.Subway
        "S" -> LineKind.Suburban
        "ICE", "IC", "EC", "ECE", "RJ", "RJX", "FLX" -> LineKind.LongDistance
        "RE", "RB", "IRE", "MEX" -> LineKind.Regional
        "STR", "Tram", "Straßenbahn", "M" -> LineKind.Tram
        else -> LineKind.Bus
    }

    private fun nameOf(prefix: String, number: String) = when (prefix) {
        "U", "S", "M", "X", "N" -> prefix + number
        "STR", "Tram", "Straßenbahn", "Bus", "Metrobus" -> number
        else -> "$prefix $number"
    }

    private fun String.tidy() = trim(' ', ':', '-', '–', '.', '"', '„', '“', '”', '«', '»').takeIf { it.isNotEmpty() }?.take(40)
}

/**
 * Notices from the countdown to the next turn whether someone walks or drives, for apps that don't say it.
 * Needs no location: 40 m less after 30 s is a pedestrian.
 */
class TravelSense {
    private class Track(var meters: Float, var at: Long, var mode: TravelMode = TravelMode.Unknown)

    private val tracks = HashMap<String, Track>()

    fun refine(key: String, stated: TravelMode, meters: Float?, now: Long, speed: Float? = null): TravelMode {
        val t = tracks.getOrPut(key) { Track(meters ?: -1f, now) }
        if (stated != TravelMode.Unknown) t.mode = stated
        else if (speed != null && speed > 8f) t.mode = TravelMode.Drive
        else if (meters != null) {
            val dt = (now - t.at) / 1000f
            val gone = t.meters - meters
            // A jump upwards is a new manoeuvre, tiny steps are rounding.
            if (t.meters < 0f || gone < 0f || dt > 180f) {
                t.meters = meters
                t.at = now
            } else if (gone >= 10f && dt >= 4f) {
                val pace = gone / dt
                if (pace > 6.5f) t.mode = TravelMode.Drive
                else if (pace < 2.3f && t.mode != TravelMode.Drive && dt >= 12f) t.mode = TravelMode.Walk
                t.meters = meters
                t.at = now
            }
        }
        return t.mode
    }

    fun forget(key: String) {
        tracks.remove(key)
    }
}
