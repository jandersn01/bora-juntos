package com.janderson.borajuntos

import com.janderson.borajuntos.data.local.*
import com.janderson.borajuntos.data.repository.RascunhoEventoRepository
import com.janderson.borajuntos.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.UUID

class PublicacaoRascunhoTest {
 // Substituto local somente deste teste; testes instrumentados verificam o DAO Room real.
 private class DaoTeste: RascunhoEventoDao {
  val linhas=MutableStateFlow<Map<Pair<String,String>,RascunhoEventoEntity>>(emptyMap())
  var falharExclusao=false
  var falharConfirmacao=false
  override fun observar(usuarioId: String)=linhas.map {m->m.values.filter {it.usuarioId==usuarioId}}
  override suspend fun obter(usuarioId: String,id: String)=linhas.value[usuarioId to id]
  override suspend fun salvar(rascunho: RascunhoEventoEntity) {
   if(rascunho.publicado && falharConfirmacao) throw IOException("Disco indisponível")
   linhas.value=linhas.value+((rascunho.usuarioId to rascunho.id) to rascunho)
  }
  override suspend fun excluir(usuarioId: String,id: String): Int {
   if(falharExclusao) throw IOException("Falha local controlada")
   val existia=linhas.value.containsKey(usuarioId to id)
   linhas.value=linhas.value-(usuarioId to id)
   return if(existia) 1 else 0
  }
 }
 private fun formulario()=RascunhoEvento(id=UUID.randomUUID().toString(),titulo="Evento de teste isolado",
  tipo="Encontro",local="Endereço manual",detalhesLocal="Número 42",inicio=21000,fim=21001)

 @Test fun respostaPerdidaMantemConteudoEIdNaNovaTentativa()=runBlocking {
  val dao=DaoTeste()
  val form=formulario()
  val remoto=mutableMapOf<String,Evento>()
  var chamadas=0
  val enviados=mutableListOf<Evento>()
  val enviar: suspend (Evento,String,String)->Unit={e,uid,_->
   chamadas++
   enviados+=e
   remoto.putIfAbsent(e.id,e.copy(organizadorId=uid))
   if(chamadas==1) throw IOException("Resposta perdida após confirmação remota")
  }
  var repo=RascunhoEventoRepository(dao,enviar)
  try {repo.publicar("uid-A","Ana",form);fail("Deve informar falha")} catch(_: IOException) {}
  assertEquals(1,remoto.size)
  assertTrue(dao.obter("uid-A",form.id)!!.publicacaoIniciada)
  // Simula reabertura; uma alteração posterior no DTO não substitui o conteúdo já enviado.
  repo=RascunhoEventoRepository(dao,enviar)
  repo.publicar("uid-A","Ana",form.copy(local="Não deve reenviar este endereço"))
  assertEquals(1,remoto.size)
  assertEquals(form.local,remoto.values.single().local)
  assertEquals(form.id,remoto.keys.single())
  assertEquals(2,enviados.size)
  assertEquals(setOf(form.local),enviados.map {it.local}.toSet())
  assertNull(dao.obter("uid-A",form.id))
 }
 @Test fun rascunhoNaoSomeEnquantoRespostaControladaEstaPendente()=runBlocking {
  val dao=DaoTeste();val form=formulario();val resposta=CompletableDeferred<Unit>()
  val repo=RascunhoEventoRepository(dao) {_,_,_->resposta.await()}
  val envio=async(start=CoroutineStart.UNDISPATCHED) {repo.publicar("uid-A","Ana",form)}
  assertNotNull(dao.obter("uid-A",form.id))
  assertTrue(dao.obter("uid-A",form.id)!!.publicacaoIniciada)
  resposta.complete(Unit);envio.await()
  assertNull(dao.obter("uid-A",form.id))
 }
 @Test fun falhaDeRemocaoDepoisDeConfirmadoRetentaSomenteLimpezaLocal()=runBlocking {
  val dao=DaoTeste();val form=formulario();var chamadas=0
  var repo=RascunhoEventoRepository(dao) {_,_,_->chamadas++}
  dao.falharExclusao=true
  assertTrue(repo.publicar("uid-A","Ana",form).limpezaPendente)
  assertTrue(dao.obter("uid-A",form.id)!!.publicado)
  dao.falharExclusao=false
  repo=RascunhoEventoRepository(dao) {_,_,_->error("Não deve repetir rede após confirmação local")}
  assertFalse(repo.publicar("uid-A","Ana",form).limpezaPendente)
  assertEquals(1,chamadas)
  assertNull(dao.obter("uid-A",form.id))
 }
 @Test fun falhaAoRegistrarConfirmacaoLocalPermiteReconfirmarMesmoId()=runBlocking {
  val dao=DaoTeste();val form=formulario();val ids=mutableSetOf<String>()
  val repo=RascunhoEventoRepository(dao) {e,_,_->ids+=e.id}
  dao.falharConfirmacao=true
  assertTrue(repo.publicar("uid-A","Ana",form).limpezaPendente)
  assertNotNull(dao.obter("uid-A",form.id))
  dao.falharConfirmacao=false
  repo.publicar("uid-A","Ana",form)
  assertEquals(setOf(form.id),ids)
  assertNull(dao.obter("uid-A",form.id))
 }
 @Test fun incompletoSalvaSemRedeMasNaoPublicaEUidNaoMistura()=runBlocking {
  val dao=DaoTeste();var chamadas=0
  val repo=RascunhoEventoRepository(dao) {_,_,_->chamadas++}
  val incompleto=RascunhoEvento(id=UUID.randomUUID().toString())
  repo.salvar("uid-A",incompleto.copy(publicado=true,publicacaoIniciada=true))
  assertFalse(repo.obter("uid-A",incompleto.id)!!.publicado)
  assertNull(repo.obter("uid-B",incompleto.id))
  try {repo.publicar("uid-A","Ana",incompleto);fail("Formulário incompleto")} catch(_: IllegalArgumentException) {}
  assertEquals(0,chamadas)
  assertNotNull(repo.obter("uid-A",incompleto.id))
  repo.salvar("uid-B",incompleto.copy(titulo="Outro proprietário"))
  repo.excluir("uid-A",incompleto.id)
  assertEquals("Outro proprietário",repo.obter("uid-B",incompleto.id)?.titulo)
 }
}
