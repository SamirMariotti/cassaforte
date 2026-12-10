package com.samirmariotti.cassaforte.data

import kotlinx.serialization.Serializable

@Serializable
data class TotpAccount(
    val id: String,
    val issuer: String = "",
    val label: String = "",
    val secret: String,
    val algorithm: String = "SHA1",
    val digits: Int = 6,
    val period: Int = 30,
    val createdAt: Long = System.currentTimeMillis()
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
    val accounts: List<TotpAccount> = emptyList(),
    val documents: List<VaultDocument> = emptyList()
)
