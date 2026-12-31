package com.freqgen.app

import com.freqgen.dsp.*
import org.json.JSONObject

internal object RenderPlanJson {
    fun encode(plan: RenderPlan): JSONObject {
        val data = JSONObject().put("left", encodeChannel(plan.left)).put("right", encodeChannel(plan.right))
            .put("route", plan.route.name).put("offset", plan.offset).put("rate", plan.rate)
        plan.linkedFromRight?.let { data.put("baseRight", it) }
        return data
    }

    fun decode(data: JSONObject): RenderPlan = RenderPlan(
        left = decodeChannel(data.getJSONObject("left")),
        right = decodeChannel(data.getJSONObject("right")),
        route = Route.valueOf(data.getString("route")),
        offset = data.getDouble("offset"),
        rate = data.getInt("rate"),
        linkedFromRight = if (data.has("baseRight")) data.getBoolean("baseRight") else null,
    )

    private fun encodeChannel(c: Channel): JSONObject = with(c.sweep) {
        JSONObject().put("wave", c.wave.name).put("hz", c.hz).put("db", c.db)
            .put("phase", c.phase).put("duty", c.duty).put("falling", c.falling)
            .put("inverted", c.inverted).put("seed", c.seed)
            .put("start", start).put("end", end).put("ms", ms).put("log", logarithmic)
            .put("direction", direction.name).put("repeats", repeats).put("gap", gapMs)
    }

    private fun decodeChannel(data: JSONObject) = with(data) {
        Channel(Wave.valueOf(getString("wave")), getDouble("hz"), getDouble("db"),
            getDouble("phase"), getDouble("duty"), getBoolean("falling"),
            getBoolean("inverted"), getLong("seed"),
            Sweep(getDouble("start"), getDouble("end"), getLong("ms"), getBoolean("log"),
                Direction.valueOf(getString("direction")), getInt("repeats"), getLong("gap")))
    }
}
