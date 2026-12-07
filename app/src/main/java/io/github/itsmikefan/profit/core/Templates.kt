package io.github.itsmikefan.profit.core

import org.json.JSONArray
import org.json.JSONObject

/** One movement pattern from seed/templates.json: what it trains and which exercises can fill it, best first. */
data class Pattern(val muscles: Map<String, Double>, val fallback: String?, val candidates: List<String>)

/** What an exercise needs and which sore joints it loads. Keys are exercise keys without "builtin:". */
data class ExerciseTag(val needs: Set<String>, val avoidIf: Set<String>, val technical: Boolean)

data class Dose(val repMin: Int, val repMax: Int, val rirMin: Int, val rirMax: Int)
data class Role(val beginner: Dose, val intermediate: Dose, val restMin: Int, val restMax: Int)

data class RuleDraft(val weekFrom: Int, val weekTo: Int, val type: String, val setFactor: Double, val rirOverride: String?, val message: String?)

/** A plan slot: a pattern plus sets; reps, RIR and rest come from the role unless given. */
data class Slot(
    val pattern: String,
    val role: String,
    val sets: Int,
    val prefer: String? = null,
    val reps: IntRange? = null,
    val rir: IntRange? = null,
    val rest: IntRange? = null,
    val superset: String? = null,
    val note: String? = null,
    /** Alternatives to use when [prefer] is picked; null = the next eligible candidates. */
    val alts: List<String>? = null,
)

data class TemplateDay(val name: String, val slots: List<Slot>)

data class Template(
    val key: String,
    val version: Int,
    val name: String,
    /** beginner, intermediate or both */
    val level: String,
    val weeks: Int,
    val warmup: String?,
    val days: List<TemplateDay>,
)

data class Library(
    val patterns: Map<String, Pattern>,
    val tags: Map<String, ExerciseTag>,
    val roles: Map<String, Role>,
    val blocks: Map<Int, List<RuleDraft>>,
    val templates: List<Template>,
) {
    fun template(key: String) = templates.first { it.key == key }

    companion object {
        fun parse(text: String): Library {
            val root = JSONObject(text)
            fun JSONArray.strings() = List(length()) { getString(it) }
            fun JSONArray.objects() = List(length()) { getJSONObject(it) }
            fun JSONObject.str(name: String) = if (!has(name) || isNull(name)) null else getString(name)
            fun JSONObject.range(name: String) = optJSONArray(name)?.let { it.getInt(0)..it.getInt(1) }
            fun dose(a: JSONArray) = Dose(a.getInt(0), a.getInt(1), a.getInt(2), a.getInt(3))
            fun <T> JSONObject.map(f: (JSONObject) -> T) = keys().asSequence().associateWith { f(getJSONObject(it)) }

            val patterns = root.getJSONObject("patterns").map { p ->
                val m = p.getJSONObject("muscles")
                Pattern(m.keys().asSequence().associateWith { m.getDouble(it) }, p.str("fallback"), p.getJSONArray("candidates").strings())
            }
            val tags = root.getJSONObject("tags").map { t ->
                ExerciseTag(t.getJSONArray("needs").strings().toSet(), t.getJSONArray("avoidIf").strings().toSet(), t.getBoolean("technical"))
            }
            val roles = root.getJSONObject("roles").map { r ->
                val rest = r.getJSONArray("rest")
                Role(dose(r.getJSONArray("beginner")), dose(r.getJSONArray("intermediate")), rest.getInt(0), rest.getInt(1))
            }
            val blocksJson = root.getJSONObject("blocks")
            val blocks = blocksJson.keys().asSequence().associate { k ->
                k.toInt() to blocksJson.getJSONArray(k).objects().map { r ->
                    RuleDraft(r.getInt("weekFrom"), r.getInt("weekTo"), r.getString("type"), r.getDouble("setFactor"), r.str("rirOverride"), r.str("message"))
                }
            }
            val templates = root.getJSONArray("templates").objects().map { t ->
                Template(
                    key = t.getString("key"), version = t.getInt("version"), name = t.getString("name"), level = t.getString("level"),
                    weeks = t.getInt("weeks"), warmup = t.str("warmup"),
                    days = t.getJSONArray("days").objects().map { d ->
                        TemplateDay(d.getString("name"), d.getJSONArray("slots").objects().map { s ->
                            Slot(
                                pattern = s.getString("pattern"), role = s.getString("role"), sets = s.getInt("sets"), prefer = s.str("prefer"),
                                reps = s.range("reps"), rir = s.range("rir"), rest = s.range("rest"), superset = s.str("superset"),
                                note = s.str("note"), alts = s.optJSONArray("alts")?.strings(),
                            )
                        })
                    },
                )
            }
            return Library(patterns, tags, roles, blocks, templates)
        }
    }
}
