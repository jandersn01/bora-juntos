package com.janderson.borajuntos.data.local

import androidx.room.Entity
import com.janderson.borajuntos.model.RascunhoEvento

@Entity(tableName = "rascunhos_eventos", primaryKeys = ["usuarioId", "id"])
data class RascunhoEventoEntity(
 val usuarioId: String,
 val id: String = "",
 val titulo: String = "",
 val tipo: String = "",
 val cep: String = "",
 val local: String = "",
 val inicio: Long? = null,
 val fim: Long? = null,
 val descricao: String = "",
 val capaUrl: String = "",
 val detalhesLocal: String = "",
 val horaInicio: Long? = null,
 val horaFim: Long? = null,
 val atualizadoEm: Long = 0,
 val publicacaoIniciada: Boolean = false,
 val publicado: Boolean = false
)

fun RascunhoEventoEntity.paraModelo() = RascunhoEvento(
 id = id,
 titulo = titulo,
 tipo = tipo,
 cep = cep,
 local = local,
 inicio = inicio,
 fim = fim,
 descricao = descricao,
 capaUrl = capaUrl,
 detalhesLocal = detalhesLocal,
 horaInicio = horaInicio,
 horaFim = horaFim,
 atualizadoEm = atualizadoEm,
 publicacaoIniciada = publicacaoIniciada,
 publicado = publicado
)
fun RascunhoEvento.paraEntity(usuarioId: String) = RascunhoEventoEntity(
 usuarioId = usuarioId,
 id = id,
 titulo = titulo,
 tipo = tipo,
 cep = cep,
 local = local,
 inicio = inicio,
 fim = fim,
 descricao = descricao,
 capaUrl = capaUrl,
 detalhesLocal = detalhesLocal,
 horaInicio = horaInicio,
 horaFim = horaFim,
 atualizadoEm = atualizadoEm,
 publicacaoIniciada = publicacaoIniciada,
 publicado = publicado
)
