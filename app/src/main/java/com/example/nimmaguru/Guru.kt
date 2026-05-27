package com.example.nimmaruru

// Data class representing a Voluntary Teacher (Guru)
data class Guru(
    val id: String = "",
    val name: String = "",
    val skills: List<String> = emptyList(),
    val village: String = "",
    val availableHours: String = "",
    val appreciationCount: Int = 0,
    val bio: String = ""
)
