package com.samirmariotti.cassaforte.data

import kotlinx.serialization.Serializable

@Serializable
data class Credential(
    val id: String,
    val title: String = "",
    val username: String = "",
    val password: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class VaultDocument(
    val id: String,
    val name: String,
    val mime: String,
    val size: Long,
    val addedAt: Long,
    val blob: String
)

@Serializable
data class VaultData(
    val version: Int = 1,
    val credentials: List<Credential> = emptyList(),
    val documents: List<VaultDocument> = emptyList()
)
