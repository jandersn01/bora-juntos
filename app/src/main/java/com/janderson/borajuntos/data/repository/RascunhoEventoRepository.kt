package com.janderson.borajuntos.data.repository

import com.janderson.borajuntos.data.local.*
import com.janderson.borajuntos.model.Evento
import com.janderson.borajuntos.model.RascunhoEvento
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.UUID

data class ResultadoPublicacao(val limpezaPendente: Boolean = false)

class RascunhoEventoRepository(
 private val dao: RascunhoEventoDao,
 private val publicarEvento: suspend (Evento, String, String) -> Unit
) {
 // Uma instância Koin: serializa edição, exclusão e publicação sem bloquear a UI.
 private val mutex=Mutex()
 private fun validarDono(usuarioId: String) {require(usuarioId.isNotBlank()) {"Sessão necessária."}}
 private fun validarId(id: String) {require(UUID.fromString(id).toString()==id) {"Identificador de rascunho inválido."}}

 fun observar(usuarioId: String) = run {
  validarDono(usuarioId)
  dao.observar(usuarioId).map {lista->lista.map {it.paraModelo()}}
 }
 suspend fun obter(usuarioId: String,id: String): RascunhoEvento? {
  validarDono(usuarioId);validarId(id)
  return dao.obter(usuarioId,id)?.paraModelo()
 }
 suspend fun salvar(usuarioId: String,rascunho: RascunhoEvento) = mutex.withLock {
  validarDono(usuarioId);validarId(rascunho.id)
  check(dao.obter(usuarioId,rascunho.id)?.publicacaoIniciada!=true) {
   "Retome a publicação antes de alterar o conteúdo enviado."
  }
  // Flags de publicação nunca são aceitas do formulário.
  dao.salvar(rascunho.copy(atualizadoEm=System.currentTimeMillis(),publicacaoIniciada=false,publicado=false).paraEntity(usuarioId))
 }
 suspend fun excluir(usuarioId: String,id: String) = mutex.withLock {
  validarDono(usuarioId);validarId(id)
  dao.excluir(usuarioId,id) // Somente local; nunca exclui o evento Firestore.
 }

 suspend fun publicar(usuarioId: String,nome: String,formulario: RascunhoEvento): ResultadoPublicacao = mutex.withLock {
  validarDono(usuarioId);validarId(formulario.id)
  val anterior=dao.obter(usuarioId,formulario.id)
  var salvo=if(anterior?.publicacaoIniciada==true) anterior else {
   val dados=formulario.copy(atualizadoEm=System.currentTimeMillis(),publicacaoIniciada=false,publicado=false).paraEntity(usuarioId)
   dao.salvar(dados)
   dados
  }
  if(!salvo.publicado) {
   val evento=salvo.paraModelo().paraEvento(usuarioId)
   // Persistir o conteúdo exato antes da rede permite retomar após timeout/processo encerrado.
   salvo=salvo.copy(publicacaoIniciada=true)
   dao.salvar(salvo)
   withTimeout(20_000) {publicarEvento(evento,usuarioId,nome)}
  }
  // Só chega aqui após confirmação remota, ou se ela já foi registrada localmente.
  try {
   dao.salvar(salvo.copy(publicado=true))
   dao.excluir(usuarioId,salvo.id)
   ResultadoPublicacao()
  } catch(e: CancellationException) {
   throw e
  } catch(e: Exception) {
   ResultadoPublicacao(limpezaPendente=true)
  }
 }
}
