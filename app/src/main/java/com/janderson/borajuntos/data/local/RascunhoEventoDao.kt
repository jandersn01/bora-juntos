package com.janderson.borajuntos.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RascunhoEventoDao {
 @Query("SELECT * FROM rascunhos_eventos WHERE usuarioId = :usuarioId ORDER BY atualizadoEm DESC, id ASC")
 fun observar(usuarioId: String): Flow<List<RascunhoEventoEntity>>

 @Query("SELECT * FROM rascunhos_eventos WHERE usuarioId = :usuarioId AND id = :id LIMIT 1")
 suspend fun obter(usuarioId: String, id: String): RascunhoEventoEntity?

 // A chave composta inclui o proprietário também na inclusão/atualização.
 @Upsert
 suspend fun salvar(rascunho: RascunhoEventoEntity)

 @Query("DELETE FROM rascunhos_eventos WHERE usuarioId = :usuarioId AND id = :id")
 suspend fun excluir(usuarioId: String, id: String): Int
}
