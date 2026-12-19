package online.aiwolfie.hatcut

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import online.aiwolfie.hatcut.engine.TemplateRecipe

internal data class SharedTemplate(val id: String, val owner: String, val public: Boolean, val recipe: TemplateRecipe) {
    val link get() = "https://hatcut-df2e4.web.app/t/$id"
}

internal object TemplateStore {
    val uid get() = requireNotNull(FirebaseAuth.getInstance().currentUser?.uid)
    // Do not retain another account's downloaded gallery on a shared phone.
    private val db by lazy {
        FirebaseFirestore.getInstance().apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
        }
    }
    private val templates get() = db.collection("templates")

    suspend fun publish(recipe: TemplateRecipe, discoverable: Boolean): SharedTemplate {
        val owner = uid
        val ref = templates.document()
        ref.set(mapOf("owner" to owner, "discoverable" to discoverable, "v" to 1,
            "recipe" to recipe.wire, "created" to FieldValue.serverTimestamp())).await()
        return SharedTemplate(ref.id, owner, discoverable, recipe)
    }

    private fun parse(doc: DocumentSnapshot): SharedTemplate {
        require(doc.getLong("v") == 1L)
        return SharedTemplate(doc.id, requireNotNull(doc.getString("owner")), doc.getBoolean("discoverable") == true,
            templateCodec.decode(requireNotNull(doc.getString("recipe"))))
    }

    suspend fun get(id: String): SharedTemplate {
        require(id.matches(Regex("[A-Za-z0-9]{20}")))
        val doc = templates.document(id).get(Source.SERVER).await()
        require(doc.exists()) { "This template has been removed or the code is incorrect." }
        return withContext(Dispatchers.Default) { parse(doc) }
    }

    suspend fun page(mine: Boolean, after: DocumentSnapshot?): Pair<List<SharedTemplate>, DocumentSnapshot?> {
        val query = if (mine) templates.whereEqualTo("owner", uid) else templates.whereEqualTo("discoverable", true)
        val ordered = query.orderBy("created", Query.Direction.DESCENDING).limit(12)
        val docs = (if (after == null) ordered else ordered.startAfter(after)).get(Source.SERVER).await().documents
        val items = withContext(Dispatchers.Default) {
            docs.mapNotNull { runCatching { parse(it) }.getOrNull() }
        }
        return items to docs.lastOrNull()?.takeIf { docs.size == 12 }
    }

    suspend fun remove(item: SharedTemplate) {
        require(item.owner == uid)
        templates.document(item.id).delete().await()
    }

    suspend fun report(item: SharedTemplate, reason: String) {
        db.collection("templateReports").document("${uid}_${item.id}").set(mapOf(
            "owner" to uid, "code" to item.id, "reason" to reason, "created" to FieldValue.serverTimestamp(),
        )).await()
    }

    suspend fun removeOwned(owner: String) {
        require(owner == uid)
        for (name in listOf("templates", "templateReports")) {
            val query = db.collection(name).whereEqualTo("owner", owner).limit(30)
            while (true) {
                val docs = query.get(Source.SERVER).await().documents
                if (docs.isEmpty()) break
                db.batch().apply { docs.forEach { delete(it.reference) } }.commit().await()
            }
        }
    }
}
