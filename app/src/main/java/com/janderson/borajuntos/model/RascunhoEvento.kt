package com.janderson.borajuntos.model

data class RascunhoEvento(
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
) {
 fun paraEvento(usuarioId: String): Evento {
  val evento = Evento(id=id, organizadorId=usuarioId, titulo=titulo, tipo=tipo, local=local,
   inicio=requireNotNull(inicio) {"Escolha a data de início."},
   fim=requireNotNull(fim) {"Escolha a data de fim."}, descricao=descricao, capaUrl=capaUrl.trim(),
   detalhesLocal=detalhesLocal, horaInicio=horaInicio, horaFim=horaFim)
  require(validarEvento(evento)==null) {validarEvento(evento).orEmpty()}
  return evento
 }
}
