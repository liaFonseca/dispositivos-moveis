package com.grupo.trilhos.data.repository

import com.grupo.trilhos.data.fake.FakeData
import com.grupo.trilhos.data.remote.api.ListsApi
import com.grupo.trilhos.data.remote.dto.AddToListRequest
import com.grupo.trilhos.data.remote.dto.CreateListRequest
import com.grupo.trilhos.data.remote.toDomain
import com.grupo.trilhos.model.FavoriteList
import kotlinx.coroutines.delay

/** Listas de favoritos com nome próprio. Dono: Pessoa C (lists-service). */
interface ListRepository {
    suspend fun getMyLists(): List<FavoriteList>
    suspend fun createList(name: String): FavoriteList
    suspend fun addToList(listId: String, postId: String)
    suspend fun removeFromList(listId: String, postId: String)
    suspend fun getPostIdsFromList(listId: String): List<String>
    suspend fun deleteList(listId: String)
}

class FakeListRepository : ListRepository {
    override suspend fun getMyLists(): List<FavoriteList> {
        delay(200)
        return FakeData.lists.toList()
    }

    override suspend fun createList(name: String): FavoriteList {
        val list = FavoriteList(FakeData.newId("l"), name, emptyList())
        FakeData.lists.add(list)
        return list
    }

    override suspend fun addToList(listId: String, postId: String) {
        val i = FakeData.lists.indexOfFirst { it.id == listId }
        if (i >= 0 && postId !in FakeData.lists[i].postIds) {
            FakeData.lists[i] = FakeData.lists[i].copy(postIds = FakeData.lists[i].postIds + postId)
        }
    }

    override suspend fun removeFromList(listId: String, postId: String) {
        val i = FakeData.lists.indexOfFirst { it.id == listId }
        if (i >= 0) FakeData.lists[i] = FakeData.lists[i].copy(postIds = FakeData.lists[i].postIds - postId)
    }

    override suspend fun getPostIdsFromList(listId: String): List<String> {
        delay(200)

        return FakeData.lists.firstOrNull { it.id == listId }?.postIds ?: emptyList()
    }
    override suspend fun deleteList(listId: String) {
        FakeData.lists.removeAll { it.id == listId }
    }
}

class RemoteListRepository(private val api: ListsApi) : ListRepository {
    override suspend fun getMyLists(): List<FavoriteList> = api.getMyLists().map { it.toDomain() }
    override suspend fun createList(name: String): FavoriteList = api.createList(CreateListRequest(name)).toDomain()
    override suspend fun addToList(listId: String, postId: String) { api.addToList(listId, AddToListRequest(postId)) }
    override suspend fun removeFromList(listId: String, postId: String) { api.removeFromList(listId, postId) }
    override suspend fun getPostIdsFromList(listId: String): List<String> {
        return getMyLists().firstOrNull { it.id == listId }?.postIds ?: emptyList()
    }
    override suspend fun deleteList(listId: String) { api.deleteList(listId) }
}
