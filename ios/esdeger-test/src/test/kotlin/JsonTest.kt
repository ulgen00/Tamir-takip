import org.junit.Assert.assertEquals
import org.junit.Test

/** iPhone'daki org.json karşılığı ile Android'in org.json'u aynı metni üretmeli ve aynı değerleri okumalı */
class JsonTest {
    private val samples = listOf(
        """{"id":"r1","date":"2026-11-30","name":"Ayşe \"Yılmaz\"","phone":"0532/123","price":1500.0,"cost":0,"st":3,"deposit":12.5,"parts":[{"id":"s1","qty":2,"cost":250.75}],"edv":null,"ok":true}""",
        """{"a":"satır1\nsatır2\ttab","b":"\u0001x","c":-0.25,"d":1.0E10,"e":123456789012,"f":[],"g":{},"h":"https://wa.me/90"}""",
        """{"tx":[{"id":"t1","type":"in","amt":900,"cat":"Tamir","date":"2026-11-30","note":"","rid":"r1"}],"x":"\\u015f"}""",
        """{"bos":"","sayi":"42","dogru":"true","dizi":["a",1,2.5,true,null,{"k":"v"}]}""",
    )
    @Test fun roundTrip() {
        for (s in samples) {
            val a = org.json.JSONObject(s).toString()
            val b = esdeger.json.JSONObject(s).toString()
            assertEquals(s, a, b)
        }
    }
    @Test fun buildAndRead() {
        fun <T> both(f: (Any) -> T) = f
        val a = org.json.JSONObject().put("name", "Mehmet/Kaya").put("price", 1500.0).put("n", 3).put("l", 1764000000000L).put("b", false)
            .put("frac", 0.1).put("arr", org.json.JSONArray().put("x").put(2)).put("o", org.json.JSONObject().put("k", "ğüşiöç İ"))
        val b = esdeger.json.JSONObject().put("name", "Mehmet/Kaya").put("price", 1500.0).put("n", 3).put("l", 1764000000000L).put("b", false)
            .put("frac", 0.1).put("arr", esdeger.json.JSONArray().put("x").put(2)).put("o", esdeger.json.JSONObject().put("k", "ğüşiöç İ"))
        assertEquals(a.toString(), b.toString())
        val s = a.toString()
        val x = org.json.JSONObject(s); val y = esdeger.json.JSONObject(s)
        for (k in listOf("name", "price", "n", "l", "b", "frac", "yok", "arr", "o")) {
            assertEquals(k, x.optString(k), y.optString(k))
            assertEquals(k, x.optString(k, "Y"), y.optString(k, "Y"))
            assertEquals(k, x.optInt(k), y.optInt(k))
            assertEquals(k, x.optLong(k), y.optLong(k))
            assertEquals(k, x.optDouble(k).toString(), y.optDouble(k).toString())
            assertEquals(k, x.optBoolean(k), y.optBoolean(k))
            assertEquals(k, x.has(k), y.has(k))
        }
        val m = mapOf("stok_ekle" to true, "kasa" to false)
        assertEquals(org.json.JSONObject(m).toString(), esdeger.json.JSONObject(m).toString())
        assertEquals(org.json.JSONArray(listOf("ana", "x")).toString(), esdeger.json.JSONArray(listOf("ana", "x")).toString())
        assertEquals(x.getJSONArray("arr").getString(1), y.getJSONArray("arr").getString(1))
        assertEquals(x.getString("price"), y.getString("price"))
        assertEquals(org.json.JSONObject().put("d", org.json.JSONObject.NULL).toString(), esdeger.json.JSONObject().put("d", esdeger.json.JSONObject.NULL).toString())
        assertEquals(org.json.JSONObject().put("n", null as Any?).toString(), esdeger.json.JSONObject().put("n", null as Any?).toString())
        val ks = org.json.JSONObject(s).keys().asSequence().toList(); val ky = esdeger.json.JSONObject(s).keys().asSequence().toList()
        assertEquals(ks, ky)
    }
}
