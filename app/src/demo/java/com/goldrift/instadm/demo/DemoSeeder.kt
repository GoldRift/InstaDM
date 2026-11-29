package com.goldrift.instadm.demo

import com.goldrift.instadm.data.ChatStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/**
 * Builds the demo database once per process. The seeder is the single source
 * for both Room and the fake protocol, so an inbox refresh and a thread open
 * always describe the same conversations.
 */
internal class DemoSeeder(private val chatStore: ChatStore) {
    private val mutex = Mutex()
    private var seed: DemoSeed? = null

    /** Threads the demo created on demand for a search result, by thread ID. */
    private val created = mutableMapOf<String, DemoPerson>()

    suspend fun reset() {
        mutex.withLock {
            created.clear()
            chatStore.clear()
            seedLocked()
        }
    }

    suspend fun ensureSeeded() {
        if (seed != null) return
        mutex.withLock {
            if (seed == null) {
                chatStore.clear()
                seedLocked()
            }
        }
    }

    suspend fun mailbox(): JSONObject {
        ensureSeeded()
        return checkNotNull(seed).mailbox
    }

    suspend fun olderConversations(): JSONObject {
        ensureSeeded()
        return checkNotNull(seed).olderConversations
    }

    suspend fun thread(threadId: String): JSONObject {
        ensureSeeded()
        return checkNotNull(seed).metaThreads[threadId]
            ?: throw IllegalArgumentException("unknown demo thread $threadId")
    }

    suspend fun olderPage(threadId: String): JSONObject? {
        ensureSeeded()
        return checkNotNull(seed).olderPages[threadId]
    }

    suspend fun replyPerson(threadId: String): DemoPerson? {
        ensureSeeded()
        return created[threadId] ?: checkNotNull(seed).replies[threadId]
    }

    /** Other members of a thread, in participant order. */
    suspend fun otherPeople(threadId: String): List<DemoPerson> {
        ensureSeeded()
        return created[threadId]?.let { listOf(it) } ?: checkNotNull(seed).others[threadId].orEmpty()
    }

    /** Demo accounts matching [query], for the offline search screen. */
    suspend fun searchUsers(query: String): List<DemoPerson> {
        ensureSeeded()
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return (checkNotNull(seed).others.values.flatten() + DemoData.searchOnly)
            .filter { person ->
                person.name.lowercase().contains(needle) ||
                    person.username.lowercase().contains(needle)
            }
            .distinctBy { it.fbid }
            .sortedBy { it.name }
    }

    /** The demo direct thread that lists [fbid] as a participant, if any. */
    suspend fun threadForPerson(fbid: Long): String? {
        ensureSeeded()
        val seed = checkNotNull(seed)
        return seed.others.entries
            .firstOrNull { (threadId, people) ->
                seed.metaThreads[threadId]?.optBoolean("is_group") == false &&
                    people.any { person -> person.fbid == fbid }
            }
            ?.key
    }

    /** A search result, whether or not the demo already has a conversation. */
    suspend fun personForFbid(fbid: Long): DemoPerson? {
        ensureSeeded()
        return (checkNotNull(seed).others.values.flatten() + DemoData.searchOnly)
            .firstOrNull { it.fbid == fbid }
    }

    /** Looks up a fictional account by the IG ID used in membership calls. */
    suspend fun personForIgId(igId: String): DemoPerson? {
        val fbid = igId.trim().toLongOrNull() ?: return null
        return personForFbid(fbid)
    }

    /** Creates the thread for a first message to an account the demo has not messaged. */
    suspend fun createThread(person: DemoPerson): String {
        ensureSeeded()
        val threadId = "demo_new_${person.username}"
        chatStore.ingestThread(DemoData.newThread(threadId, person))
        created[threadId] = person
        return threadId
    }

    /** Updates in-memory demo snapshots after adding members so later refreshes keep them. */
    suspend fun addMembers(threadId: String, added: List<DemoPerson>) {
        if (added.isEmpty()) return
        ensureSeeded()
        mutex.withLock {
            val current = seed ?: return@withLock
            updateParticipantsInThreadJson(current.metaThreads[threadId]?.optJSONObject("thread"), add = added)
            updateParticipantsInThreadJson(findMailboxThread(current.mailbox, threadId), add = added)
        }
    }

    /** Updates in-memory demo snapshots after removing a member so later refreshes keep them removed. */
    suspend fun removeMember(threadId: String, userIgId: String) {
        if (userIgId.isBlank()) return
        ensureSeeded()
        mutex.withLock {
            val current = seed ?: return@withLock
            val meta = current.metaThreads[threadId]
            updateParticipantsInThreadJson(meta?.optJSONObject("thread"), removeIgId = userIgId)
            removeFromJsonArray(meta?.optJSONArray("admin_user_ids"), userIgId)
            updateParticipantsInThreadJson(findMailboxThread(current.mailbox, threadId), removeIgId = userIgId)
        }
    }

    /** Removes a left group from the demo mailbox snapshot so pull-to-refresh does not resurrect it. */
    suspend fun leaveGroup(threadId: String) {
        if (threadId.isBlank()) return
        ensureSeeded()
        mutex.withLock {
            val current = seed ?: return@withLock
            val threads = current.mailbox.optJSONArray("threads") ?: return@withLock
            val kept = org.json.JSONArray()
            for (index in 0 until threads.length()) {
                val item = threads.optJSONObject(index) ?: continue
                if (item.optString("id") != threadId) kept.put(item)
            }
            current.mailbox.put("threads", kept)
        }
    }

    private fun findMailboxThread(mailbox: JSONObject, threadId: String): JSONObject? {
        val threads = mailbox.optJSONArray("threads") ?: return null
        for (index in 0 until threads.length()) {
            val item = threads.optJSONObject(index) ?: continue
            if (item.optString("id") == threadId) return item
        }
        return null
    }

    private fun updateParticipantsInThreadJson(
        threadJson: JSONObject?,
        add: List<DemoPerson> = emptyList(),
        removeIgId: String = "",
    ) {
        if (threadJson == null) return
        val existing = threadJson.optJSONArray("participants") ?: org.json.JSONArray()
        val updated = org.json.JSONArray()
        val seenIgIds = HashSet<String>()
        for (index in 0 until existing.length()) {
            val item = existing.optJSONObject(index) ?: continue
            val igId = item.optString("ig_id")
            if (removeIgId.isNotBlank() && igId == removeIgId) continue
            seenIgIds.add(igId)
            updated.put(item)
        }
        for (person in add) {
            val igId = person.fbid.toString()
            if (seenIgIds.add(igId)) {
                updated.put(
                    JSONObject()
                        .put("ig_id", igId)
                        .put("fbid", person.fbid)
                        .put("username", person.username)
                        .put("name", person.name)
                        .put("avatar_url", "")
                        .put("is_viewer", person.isViewer),
                )
            }
        }
        threadJson.put("participants", updated)
    }

    private fun removeFromJsonArray(array: org.json.JSONArray?, value: String) {
        if (array == null || value.isBlank()) return
        for (index in array.length() - 1 downTo 0) {
            if (array.optString(index) == value) array.remove(index)
        }
    }

    private suspend fun seedLocked() {
        val built = DemoData.build(System.currentTimeMillis())
        chatStore.ingestMailbox(built.mailbox)
        built.fullThreads.values.forEach { chatStore.ingestThread(it) }
        seed = built
    }
}
