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
