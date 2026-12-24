package app.islet.core

import app.islet.service.NotificationParser
import app.islet.service.Payments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Other apps write in the language of the device, so the parsers have to read all of them. */
class LanguagesTest {
    private val maps = "com.google.android.apps.maps"

    @Test
    fun readsSimplifiedChineseTransit() {
        val t = TripParser.parse(maps, listOf("在人民广场站下车", "地铁2号线 开往徐泾东方向 · 3站", "18分钟 · 14:26到达"))
        assertEquals(TravelMode.Transit, t.mode)
        assertEquals("2号线", t.line)
        assertEquals(LineKind.Subway, t.kind)
        assertEquals("徐泾东", t.direction)
        assertEquals("人民广场", t.stop)
        assertEquals(StopAction.Exit, t.action)
        assertEquals(3, t.stopsLeft)
        assertEquals(18, t.minutes)
        assertEquals("14:26", t.arrival)
    }

    @Test
    fun readsTraditionalChineseTransit() {
        val t = TripParser.parse(maps, listOf("在台北車站轉乘", "淡水信義線 往淡水 · 2 站", "3 分鐘後發車 · 第 2 月台", "1 小時 5 分鐘"))
        assertEquals("淡水信義線", t.line)
        assertEquals("淡水", t.direction)
        assertEquals(StopAction.Transfer, t.action)
        assertEquals("台北車", t.stop!!.take(3))
        assertEquals(2, t.stopsLeft)
        assertEquals(3, t.departsIn)
        assertEquals("2", t.platform)
        assertEquals(65, t.minutes)
        assertEquals(LineKind.Bus, TripParser.parse(maps, listOf("乘坐 128路公交", "5站")).kind)
        assertEquals(LineKind.LongDistance, TripParser.parse(maps, listOf("G1234 开往上海虹桥", "14:05发车 晚点6分钟")).let { assertEquals(6, it.delay); assertEquals("14:05", it.departure); it.kind })
    }

    @Test
    fun readsChineseTurnsAndDistances() {
        assertEquals(200f, Directions.meters("200米后右转进入中山路")!!, 0.1f)
        assertEquals(1500f, Directions.meters("1.5 公里")!!, 0.1f)
        assertNull(Directions.meters("时速 50公里/小时"))
        assertEquals(1f, Directions.turn("200米后右转进入中山路")!!, 0f)
        assertEquals(-1f, Directions.turn("左轉進入公園路")!!, 0f)
        assertEquals(0.5f, Directions.turn("靠右行驶")!!, 0f)
        assertEquals(-1.3f, Directions.turn("请掉头")!!, 0f)
        assertEquals(0f, Directions.turn("直行")!!, 0f)
        assertEquals(TravelMode.Walk, TripParser.parse(maps, listOf("80米", "右转进入公园路", "12分钟 · 950米")).mode)
        assertEquals(TravelMode.Drive, TripParser.parse(maps, listOf("2公里", "从 14 出口驶出高速")).mode)
    }

    @Test
    fun readsNorthAmericanAndBritishTransit() {
        val ny = TripParser.parse(maps, listOf("Get off at Union Square", "Q train towards Coney Island · 3 stops", "Arrive at 2:26 PM · 18 min"))
        assertEquals("Q", ny.line)
        assertEquals(LineKind.Subway, ny.kind)
        assertEquals("Coney Island", ny.direction)
        assertEquals("Union Square", ny.stop)
        assertEquals("2:26 PM", ny.arrival)
        val london = TripParser.parse(maps, listOf("Board at Bank", "Central line towards Ealing Broadway", "Platform 5 · in 2 min"))
        assertEquals("Central", london.line)
        assertEquals(LineKind.Subway, london.kind)
        assertEquals("5", london.platform)
        assertEquals(StopAction.Board, london.action)
        assertEquals("Bank", london.stop)
        assertEquals("Line 1", TripParser.parse(maps, listOf("Line 1 towards Finch", "4 stops")).line)
        assertEquals(LineKind.Tram, TripParser.parse(maps, listOf("501 streetcar towards Neville Park", "6 stops")).kind)
    }

    @Test
    fun knowsMilesFromKilometres() {
        assertTrue(Directions.imperial("0.5 mi")!!)
        assertTrue(Directions.imperial("500 ft")!!)
        assertTrue(Directions.imperial("200 yd")!!)
        assertFalse(Directions.imperial("350 m")!!)
        assertFalse(Directions.imperial("1.5公里")!!)
        assertNull(Directions.imperial("Main Street"))
        assertEquals(1609f, Directions.meters("1 mile")!!, 1f)
        assertEquals(91.44f, Directions.meters("100 yards")!!, 0.1f)
    }

    @Test
    fun knowsChineseButtons() {
        assertEquals(ActionRole.Answer, roleFor("接听"))
        assertEquals(ActionRole.Decline, roleFor("拒接"))
        assertEquals(ActionRole.HangUp, roleFor("掛斷"))
        assertEquals(ActionRole.HangUp, roleFor("结束通话"))
        assertEquals(ActionRole.Mute, roleFor("靜音"))
        assertEquals(ActionRole.Speaker, roleFor("扬声器"))
        assertEquals(ActionRole.Pause, roleFor("暂停"))
        assertEquals(ActionRole.Resume, roleFor("繼續"))
        assertEquals(ActionRole.Stop, roleFor("停止"))
        assertEquals(ActionRole.Add, roleFor("+1 分钟"))
        assertEquals(ActionRole.Snooze, roleFor("延後"))
    }

    @Test
    fun readsFrenchTransit() {
        val t = TripParser.parse(maps, listOf("Descendez à Châtelet dans 3 arrêts", "Métro 1 · direction La Défense", "18 min · Arrivée à 14:26"))
        assertEquals(TravelMode.Transit, t.mode)
        assertEquals("M1", t.line)
        assertEquals(LineKind.Subway, t.kind)
        assertEquals("La Défense", t.direction)
        assertEquals("Châtelet", t.stop)
        assertEquals(StopAction.Exit, t.action)
        assertEquals(3, t.stopsLeft)
        assertEquals(18, t.minutes)
        assertEquals("14:26", t.arrival)
        val rer = TripParser.parse(maps, listOf("Montez à l’arrêt Nation", "RER A vers Marne-la-Vallée – Chessy", "Voie 2 · départ dans 4 min · retard de 5 min", "1 h 12 min"))
        assertEquals("RER A", rer.line)
        assertEquals(LineKind.Suburban, rer.kind)
        assertEquals("Marne-la-Vallée – Chessy", rer.direction)
        assertEquals("Nation", rer.stop)
        assertEquals(StopAction.Board, rer.action)
        assertEquals("2", rer.platform)
        assertEquals(4, rer.departsIn)
        assertEquals(5, rer.delay)
        assertEquals(72, rer.minutes)
        val tgv = TripParser.parse("com.vsct.vsc.mobile.horaireetresa.android", listOf("TGV INOUI 6607", "Départ à 14h05 · voie B", "Arrivée à 16h02"))
        assertEquals("TGV 6607", tgv.line)
        assertEquals(LineKind.LongDistance, tgv.kind)
        assertEquals("14:05", tgv.departure)
        assertEquals("16:02", tgv.arrival)
        assertEquals("B", tgv.platform)
    }

    @Test
    fun readsFrenchLines() {
        fun line(text: String) = TripParser.parse(maps, listOf(text, "Prochain arrêt : Bastille")).let { it.line to it.kind }
        assertEquals("M14" to LineKind.Subway, line("M14 vers Olympiades"))
        assertEquals("4" to LineKind.Subway, line("Ligne 4 du métro"))
        assertEquals("M1" to LineKind.Subway, line("Métro ligne 1"))
        assertEquals("T3a" to LineKind.Tram, line("T3a direction Porte de Vincennes"))
        assertEquals("72" to LineKind.Bus, line("Bus 72 vers Hôtel de Ville"))
        assertEquals("L" to LineKind.Suburban, line("Transilien L"))
        assertEquals("TER 17205" to LineKind.Regional, line("TER 17205"))
        val change = TripParser.parse(maps, listOf("Correspondance : Gare de Lyon", "Bus 63", "Descente : Jussieu"))
        assertEquals("the exit comes first, as in the other languages", "Jussieu", change.stop)
        assertEquals("Gare de Lyon", TripParser.parse(maps, listOf("Changez à Gare de Lyon", "Bus 63")).stop)
        assertEquals(1, TripParser.parse(maps, listOf("Prochain arrêt : Bastille", "Bus 63")).stopsLeft)
    }

    @Test
    fun departureAndArrivalInTwoLines() {
        for (texts in listOf(listOf("U2 Richtung Pankow", "Abfahrt 14:05", "Ankunft 14:26"), listOf("Q train towards Coney Island", "Departs 14:05", "Arrival 14:26"), listOf("M1 vers La Défense", "Départ 14:05", "Arrivée 14:26"))) {
            val t = TripParser.parse(maps, texts)
            assertEquals("14:05", t.departure)
            assertEquals("not the departure", "14:26", t.arrival)
        }
        assertEquals("14:26", TripParser.parse(maps, listOf("U2 Richtung Pankow", "14:26 Uhr Ankunft")).arrival)
    }

    /** The words of Google Maps itself. */
    @Test
    fun readsGoogleMapsInFrench() {
        fun trip(vararg texts: String) = TripParser.parse(maps, texts.toList())
        assertEquals(StopAction.Board to "Bastille", trip("Montez à \"Bastille\"", "Métro 1").let { it.action to it.stop })
        assertEquals(StopAction.Exit to "Châtelet", trip("Sortez à \"Châtelet\"", "Métro 1").let { it.action to it.stop })
        assertEquals(StopAction.Transfer to "Nation", trip("Changez à \"Nation\"", "Métro 1").let { it.action to it.stop })
        val board = trip("Prenez la ligne RER A à Gare de Lyon", "Départ : 14:05", "Arrivée vers 14:26", "Retardé (6 min)")
        assertEquals("RER A", board.line)
        assertEquals("Gare de Lyon", board.stop)
        assertEquals("14:05", board.departure)
        assertEquals("14:26", board.arrival)
        assertEquals(6, board.delay)
        assertNull("not a stop", trip("Montez à bord en tête pour vous rapprocher de la sortie", "Métro 1").stop)
        assertEquals("14:26", trip("Vous arriverez à 14:26", "Continuer sur N20").arrival)
    }

    @Test
    fun readsFrenchTurnsAndRoads() {
        assertEquals(200f, Directions.meters("Dans 200 m, tournez à droite sur la rue des Tilleuls")!!, 0.1f)
        assertEquals(1500f, Directions.meters("1,5 kilomètres")!!, 0.1f)
        assertEquals(1f, Directions.turn("Tournez à droite")!!, 0f)
        assertEquals(-1f, Directions.turn("Prendre à gauche sur l’allée du Parc")!!, 0f)
        assertEquals(0.5f, Directions.turn("Serrez à droite")!!, 0f)
        assertEquals(-0.5f, Directions.turn("Tournez légèrement à gauche")!!, 0f)
        assertEquals(-1.3f, Directions.turn("Faites demi-tour")!!, 0f)
        assertEquals("not to the right", 0f, Directions.turn("Continuez tout droit")!!, 0f)
        fun mode(vararg texts: String) = TripParser.parse(maps, texts.toList()).mode
        assertEquals("a road, not a night bus", TravelMode.Drive, mode("300 m", "Continuer sur N20", "14:26 · 12 min"))
        assertEquals(TravelMode.Drive, mode("2 km", "Rejoindre la D906"))
        assertEquals(TravelMode.Drive, mode("2 km", "Prendre la sortie 14 vers Lyon"))
        assertEquals("a street that is called station", TravelMode.Drive, mode("400 m", "Tournez à gauche sur la rue de la Gare", "9 km · 14 min"))
        assertEquals(TravelMode.Walk, mode("80 m", "Tournez à droite sur le quai de Seine", "950 m · 12 min"))
        assertEquals(TravelMode.Walk, mode("À pied", "Marchez vers le nord"))
        assertEquals(TravelMode.Bike, mode("200 m", "Suivre la piste cyclable"))
        assertEquals("GH-482-KM", TripParser.parse("com.ubercab", listOf("Julien arrive dans 3 min", "Toyota Corolla · GH-482-KM")).plate)
    }

    @Test
    fun knowsFrenchButtons() {
        for ((label, role) in listOf(
            "Répondre" to ActionRole.Answer, "Accepter" to ActionRole.Answer, "Refuser" to ActionRole.Decline, "Raccrocher" to ActionRole.HangUp, "Mettre fin à l’appel" to ActionRole.HangUp,
            "Couper le micro" to ActionRole.Mute, "Muet" to ActionRole.Mute, "Haut-parleur" to ActionRole.Speaker, "Répéter" to ActionRole.Snooze, "Décrocher" to ActionRole.Answer, "Couper le son" to ActionRole.Mute, "Réactiver le son" to ActionRole.Mute, "Rappeler" to ActionRole.Generic,
            "Interrompre" to ActionRole.Pause, "Suspendre" to ActionRole.Pause, "Pause" to ActionRole.Pause, "Mettre en pause" to ActionRole.Pause,
            "Reprendre" to ActionRole.Resume, "Démarrer" to ActionRole.Resume, "Commencer" to ActionRole.Resume, "Intervalle" to ActionRole.Lap, "Arrêter tous les minuteurs" to ActionRole.Stop, "Fermer" to ActionRole.Stop, "Tour" to ActionRole.Lap, "Ajouter 1 min" to ActionRole.Add, "+1 min" to ActionRole.Add,
            "Arrêter" to ActionRole.Stop, "Annuler" to ActionRole.Stop, "Réinitialiser" to ActionRole.Stop, "Ignorer" to ActionRole.Stop,
            "Arrêter le minuteur" to ActionRole.Stop, "Mettre le minuteur en pause" to ActionRole.Pause, "Répondre par SMS" to ActionRole.Generic, "Retour" to ActionRole.Generic,
        )) assertEquals(label, role, roleFor(label))
        assertEquals("a hiking app", ActionRole.Stop, roleFor("Tour beenden"))
        assertTrue(Skip.means(Skip.Press.Play, "Lecture"))
        assertTrue(Skip.means(Skip.Press.Play, "Reprendre"))
        assertTrue(Skip.means(Skip.Press.Play, "Lire"))
        assertTrue(Skip.means(Skip.Press.Pause, "Mettre en pause"))
        assertTrue(Skip.means(Skip.Press.Next, "Titre suivant"))
        assertTrue(Skip.means(Skip.Press.Next, "Piste suivante"))
        assertTrue(Skip.means(Skip.Press.Previous, "Titre précédent"))
        for (other in listOf("Ajouter à la liste de lecture", "Vitesse de lecture", "Lecture aléatoire", "Lecture en boucle", "Lire ensuite")) assertFalse(other, Skip.means(Skip.Press.Play, other))
        assertTrue(NotificationParser.saysDone("IMG_2041.jpg reçu"))
        assertTrue(NotificationParser.saysDone("Partage Bluetooth : fichiers envoyés"))
        assertFalse(NotificationParser.saysDone("Partage Bluetooth : fichier IMG_2041.jpg non envoyé"))
        assertFalse(NotificationParser.saysDone("Réception du fichier de \"Pixel\" interrompue"))
        assertFalse(NotificationParser.saysDone("Le fichier n’a pas été envoyé"))
        assertFalse(NotificationParser.saysDone("Échec de l’envoi"))
        assertEquals("12,40 €", Payments.parse("com.google.android.apps.walletnfcrel", "Boulangerie Morel", "12,40 € avec Visa ••4821", null)?.amount)
    }

    @Test
    fun readsOtherCurrencies() {
        val wallet = "com.google.android.apps.walletnfcrel"
        fun amount(text: String) = Payments.parse(wallet, "Shop", text, null)?.amount
        assertEquals("£8.40", amount("£8.40 with Visa ••4821"))
        assertEquals("NT$180", amount("使用 Visa ••4821 支付 NT$180"))
        assertEquals("CA$12.40", amount("CA$12.40 with Visa ••4821"))
        assertEquals("¥42.00", amount("¥42.00 · Visa ••4821"))
        assertEquals("CHF 1’204.50", amount("CHF 1’204.50 mit Visa ••4821"))
        assertEquals("€ 12,40", amount("€ 12,40 mit Visa ••4821"))
        assertTrue(NotificationParser.saysDone("IMG_2041.jpg 已接收"))
        assertFalse(NotificationParser.saysDone("发送失败"))
    }
}
