package com.example.data.local

import com.example.model.AgreementAttachment
import com.example.model.AgreementVersion
import com.example.model.AmendmentDiffItem
import com.example.model.DisputeReply
import com.example.model.Party
import com.example.model.Witness
import org.json.JSONArray
import org.json.JSONObject

object MeethaqJsonMapper {

    fun stringListToJson(list: List<String>): String =
        JSONArray().apply { list.forEach { put(it) } }.toString()

    fun jsonToStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(arr.optString(i, ""))
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun partiesToJson(parties: List<Party>): String {
        val arr = JSONArray()
        parties.forEach { p ->
            arr.put(JSONObject().apply {
                put("uid", p.uid ?: JSONObject.NULL)
                put("name", p.name)
                put("email", p.email)
                put("phone", p.phone)
                put("role", p.role)
                put("verifiedPhone", p.verifiedPhone)
                put("biometricVerified", p.biometricVerified)
                put("approved", p.approved)
                put("credentialId", p.credentialId ?: JSONObject.NULL)
                put("signedAtMillis", p.signedAtMillis ?: JSONObject.NULL)
                put("verificationMethod", p.verificationMethod ?: JSONObject.NULL)
                put("signatureHash", p.signatureHash ?: JSONObject.NULL)
            })
        }
        return arr.toString()
    }

    fun jsonToParties(raw: String?): List<Party> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        Party(
                            uid = obj.optStringOrNull("uid"),
                            name = obj.optString("name", ""),
                            email = obj.optString("email", ""),
                            phone = obj.optString("phone", ""),
                            role = obj.optString("role", "طرف"),
                            verifiedPhone = obj.optBoolean("verifiedPhone", false),
                            biometricVerified = obj.optBoolean("biometricVerified", false),
                            approved = obj.optBoolean("approved", false),
                            credentialId = obj.optStringOrNull("credentialId"),
                            signedAtMillis = if (obj.isNull("signedAtMillis")) null else obj.optLong("signedAtMillis"),
                            verificationMethod = obj.optStringOrNull("verificationMethod"),
                            signatureHash = obj.optStringOrNull("signatureHash")
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun witnessesToJson(witnesses: List<Witness>): String {
        val arr = JSONArray()
        witnesses.forEach { w ->
            arr.put(JSONObject().apply {
                put("uid", w.uid ?: JSONObject.NULL)
                put("name", w.name)
                put("email", w.email)
                put("phone", w.phone)
                put("nationalId", w.nationalId ?: JSONObject.NULL)
                put("approvedAtMillis", w.approvedAtMillis ?: JSONObject.NULL)
                put("verifiedPhone", w.verifiedPhone)
                put("biometricVerified", w.biometricVerified)
                put("credentialId", w.credentialId ?: JSONObject.NULL)
                put("verificationMethod", w.verificationMethod ?: JSONObject.NULL)
                put("signatureHash", w.signatureHash ?: JSONObject.NULL)
            })
        }
        return arr.toString()
    }

    fun jsonToWitnesses(raw: String?): List<Witness> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        Witness(
                            uid = obj.optStringOrNull("uid"),
                            name = obj.optString("name", ""),
                            email = obj.optString("email", ""),
                            phone = obj.optString("phone", ""),
                            nationalId = obj.optStringOrNull("nationalId"),
                            approvedAtMillis = if (obj.isNull("approvedAtMillis")) null else obj.optLong("approvedAtMillis"),
                            verifiedPhone = obj.optBoolean("verifiedPhone", false),
                            biometricVerified = obj.optBoolean("biometricVerified", false),
                            credentialId = obj.optStringOrNull("credentialId"),
                            verificationMethod = obj.optStringOrNull("verificationMethod"),
                            signatureHash = obj.optStringOrNull("signatureHash")
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun attachmentsToJson(list: List<AgreementAttachment>): String {
        val arr = JSONArray()
        list.forEach { a -> arr.put(attachmentToObj(a)) }
        return arr.toString()
    }

    fun jsonToAttachments(raw: String?): List<AgreementAttachment> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(objToAttachment(obj))
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun attachmentToJson(att: AgreementAttachment?): String? =
        att?.let { attachmentToObj(it).toString() }

    fun jsonToAttachment(raw: String?): AgreementAttachment? {
        if (raw.isNullOrBlank()) return null
        return try {
            objToAttachment(JSONObject(raw))
        } catch (_: Throwable) {
            null
        }
    }

    private fun attachmentToObj(a: AgreementAttachment): JSONObject = JSONObject().apply {
        put("fileName", a.fileName)
        put("mimeType", a.mimeType)
        put("sizeBytes", a.sizeBytes)
        put("sha256Hash", a.sha256Hash)
    }

    private fun objToAttachment(obj: JSONObject): AgreementAttachment = AgreementAttachment(
        fileName = obj.optString("fileName", ""),
        mimeType = obj.optString("mimeType", ""),
        sizeBytes = obj.optLong("sizeBytes", 0L),
        sha256Hash = obj.optString("sha256Hash", "")
    )

    fun versionsToJson(versions: List<AgreementVersion>): String {
        val arr = JSONArray()
        versions.forEach { v ->
            arr.put(JSONObject().apply {
                put("versionId", v.versionId)
                put("hash", v.hash)
                put("createdAtMillis", v.createdAtMillis)
                put("approvedBy", JSONArray().apply { v.approvedBy.forEach { put(it) } })
            })
        }
        return arr.toString()
    }

    fun jsonToVersions(raw: String?): List<AgreementVersion> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val byArr = obj.optJSONArray("approvedBy")
                    val byList = if (byArr != null) {
                        buildList(byArr.length()) {
                            for (j in 0 until byArr.length()) add(byArr.optString(j, ""))
                        }
                    } else emptyList()
                    add(
                        AgreementVersion(
                            versionId = obj.optString("versionId", "v1"),
                            hash = obj.optString("hash", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            approvedBy = byList
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun diffItemsToJson(items: List<AmendmentDiffItem>): String {
        val arr = JSONArray()
        items.forEach { d ->
            arr.put(JSONObject().apply {
                put("fieldLabel", d.fieldLabel)
                put("oldValue", d.oldValue)
                put("newValue", d.newValue)
            })
        }
        return arr.toString()
    }

    fun jsonToDiffItems(raw: String?): List<AmendmentDiffItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        AmendmentDiffItem(
                            fieldLabel = obj.optString("fieldLabel", ""),
                            oldValue = obj.optString("oldValue", ""),
                            newValue = obj.optString("newValue", "")
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun repliesToJson(replies: List<DisputeReply>): String {
        val arr = JSONArray()
        replies.forEach { r ->
            arr.put(JSONObject().apply {
                put("authorUid", r.authorUid)
                put("authorName", r.authorName)
                put("message", r.message)
                put("createdAtMillis", r.createdAtMillis)
            })
        }
        return arr.toString()
    }

    fun jsonToReplies(raw: String?): List<DisputeReply> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        DisputeReply(
                            authorUid = obj.optString("authorUid", ""),
                            authorName = obj.optString("authorName", ""),
                            message = obj.optString("message", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun mapToJson(map: Map<String, Any>?): String? {
        if (map.isNullOrEmpty()) return null
        return mapToJSONObject(map).toString()
    }

    fun jsonToMap(raw: String?): Map<String, Any> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            jsonObjectToMap(JSONObject(raw))
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun mapToJSONObject(map: Map<String, Any>): JSONObject {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            obj.put(k, anyToJsonValue(v))
        }
        return obj
    }

    private fun anyToJsonValue(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is Map<*, *> -> {
            val sub = JSONObject()
            value.forEach { (k, v) ->
                if (k != null) sub.put(k.toString(), anyToJsonValue(v))
            }
            sub
        }
        is Iterable<*> -> JSONArray().apply { value.forEach { put(anyToJsonValue(it)) } }
        is Boolean, is Int, is Long, is Double, is Float, is String -> value
        else -> value.toString()
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any> {
        val out = linkedMapOf<String, Any>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val v = obj.opt(key)
            if (v != null && v != JSONObject.NULL) {
                out[key] = jsonValueToAny(v)
            }
        }
        return out
    }

    private fun jsonValueToAny(v: Any): Any = when (v) {
        is JSONObject -> jsonObjectToMap(v)
        is JSONArray -> buildList(v.length()) {
            for (i in 0 until v.length()) {
                val elem = v.opt(i)
                if (elem != null && elem != JSONObject.NULL) add(jsonValueToAny(elem))
            }
        }
        else -> v
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
}
