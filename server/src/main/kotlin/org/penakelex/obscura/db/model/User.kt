package org.penakelex.obscura.db.model

import kotlin.uuid.Uuid

data class User(
    val id: Uuid,
    val email: String,
    val passwordHash: String,
)
