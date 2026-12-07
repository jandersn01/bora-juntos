package com.janderson.borajuntos.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

const val NOME_BANCO_RASCUNHOS = "bora_juntos_rascunhos.db"

@Database(entities = [RascunhoEventoEntity::class], version = 1, exportSchema = true)
abstract class BoraJuntosDatabase : RoomDatabase() {
 abstract fun rascunhoEventoDao(): RascunhoEventoDao
}
