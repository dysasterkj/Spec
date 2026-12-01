package com.kjota.spec.data

data class Message(
    val id: Long,
    val pkg: String,
    val sender: String,  // nombre del chat (contacto o grupo)
    val author: String,  // en grupos, quien escribio; vacio en chats 1 a 1
    val text: String,
    val timestamp: Long
)

data class MediaItem(
    val id: Long,
    val pkg: String,
    val sender: String,
    val path: String,
    val type: String, // "voice", "audio", "image", "video"
    val timestamp: Long
)
