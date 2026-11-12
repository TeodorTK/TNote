package ro.tnote.app.domain.blocks

import org.json.JSONArray
import org.json.JSONObject

/** Serializare blocuri <-> JSON (org.json, fara dependinte in plus). */
object BlockCodec {
    fun encode(blocks: List<Block>): String {
        val arr = JSONArray()
        for (b in blocks) {
            val o = JSONObject()
            o.put("id", b.id)
            o.put("t", b.type.name)
            if (b.text.isNotEmpty()) o.put("x", b.text)
            if (b.spans.isNotEmpty()) {
                val sa = JSONArray()
                b.spans.forEach { sa.put(JSONArray(listOf(it.start, it.end, it.flags, it.color, it.bg))) }
                o.put("s", sa)
            }
            if (b.indent != 0) o.put("i", b.indent)
            if (b.checked) o.put("c", true)
            if (b.uri.isNotEmpty()) o.put("u", b.uri)
            if (b.name.isNotEmpty()) o.put("n", b.name)
            if (b.mime.isNotEmpty()) o.put("m", b.mime)
            if (b.cells.isNotEmpty()) o.put("g", JSONArray(b.cells.map { JSONArray(it) }))
            arr.put(o)
        }
        return arr.toString()
    }

    fun decode(json: String): List<Block> = runCatching {
        val arr = JSONArray(json)
        List(arr.length()) { idx ->
            val o = arr.getJSONObject(idx)
            val spans = o.optJSONArray("s")?.let { sa ->
                List(sa.length()) { k ->
                    val a = sa.getJSONArray(k)
                    Span(a.getInt(0), a.getInt(1), a.getInt(2), a.getInt(3), a.getInt(4))
                }
            } ?: emptyList()
            val cells = o.optJSONArray("g")?.let { ga ->
                List(ga.length()) { r ->
                    val row = ga.getJSONArray(r)
                    List(row.length()) { c -> row.getString(c) }
                }
            } ?: emptyList()
            Block(
                id = o.optString("id").ifEmpty { java.util.UUID.randomUUID().toString() },
                type = runCatching { BlockType.valueOf(o.getString("t")) }.getOrDefault(BlockType.PARAGRAPH),
                text = o.optString("x"),
                spans = spans,
                indent = o.optInt("i"),
                checked = o.optBoolean("c"),
                uri = o.optString("u"),
                name = o.optString("n"),
                mime = o.optString("m"),
                cells = cells,
            )
        }
    }.getOrDefault(emptyList())

    fun attachmentsOf(json: String): List<String> =
        decode(json).filter { it.type == BlockType.IMAGE || it.type == BlockType.FILE }.map { it.uri }
}
