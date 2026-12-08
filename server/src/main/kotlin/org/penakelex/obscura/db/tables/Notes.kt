package org.penakelex.obscura.db.tables

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.datetime.timestamp

object Notes : Table("notes") {
    val id = uuid("id").autoGenerate()

    val userId = reference("user_id", Users.id)
    val encryptedData = binary("encrypted_data")
    val cipherType = short("cipher_type") // Возможно, имеет смысл уменьшить размер
    val updatedAt = timestamp("updated_at")
    val serverUpdatedAt = timestamp("server_updated_at")
    val isDeleted = bool("is_deleted").default(false)

    init {
        index(false, userId, updatedAt)
        index(false, isDeleted, updatedAt)
        index(false, userId, serverUpdatedAt)
    }

    override val primaryKey = PrimaryKey(id)
}
