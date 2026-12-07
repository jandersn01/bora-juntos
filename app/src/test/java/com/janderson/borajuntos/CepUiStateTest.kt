package com.janderson.borajuntos

import com.janderson.borajuntos.ui.viewmodel.*
import com.janderson.borajuntos.model.Evento
import com.janderson.borajuntos.data.repository.EventosSnapshot
import com.janderson.borajuntos.model.EventoItem
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class CepUiStateTest {
 @Test fun respostaControladaBloqueiaEnvioAteEnderecoSerAplicado() = runBlocking {
  val consulta=CepUiState.Loading("60000000",1)
  var estado=EventosUiState(cep=consulta)
  var formulario=Evento(id="e",local="Manual anterior",detalhesLocal="Número 42")
  val enviados=mutableListOf<Evento>()
  val resposta=CompletableDeferred<String>()
  val requisicao=launch(start=CoroutineStart.UNDISPATCHED) {
   estado=estado.copy(cep=concluirConsultaCep(estado.cep,consulta,Result.success(resposta.await())))
  }
  // Mesmo predicado usado no botão e na entrada de EventosViewModel.salvar.
  fun tentarEnviar() {
   if(!estado.podeSalvarEvento) return
   estado=estado.copy(gravando=true)
   enviados+=formulario
  }
  tentarEnviar()
  assertTrue(enviados.isEmpty())
  resposta.complete("Rua A, Centro, Fortaleza, CE")
  requisicao.join()
  // A resposta chegou, mas a View ainda não aplicou o endereço.
  tentarEnviar()
  assertTrue(enviados.isEmpty())
  val sucesso=estado.cep as CepUiState.Success
  formulario=formulario.copy(local=sucesso.endereco)
  estado=estado.copy(cep=CepUiState.Idle) // consumirEndereco, após aplicar.
  tentarEnviar()
  tentarEnviar() // envio duplicado enquanto gravando também é rejeitado.
  assertEquals(1,enviados.size)
  assertEquals("Rua A, Centro, Fortaleza, CE",enviados.single().local)
  assertEquals("Número 42",enviados.single().detalhesLocal)
 }
 @Test fun erroDeConsultaPermiteEnviarEnderecoManualSemApagarDetalhes() {
  val consulta=CepUiState.Loading("60000000",1)
  val formulario=Evento(local="Endereço manual",detalhesLocal="Fundos")
  val estado=EventosUiState(cep=concluirConsultaCep(consulta,consulta,Result.failure(IOException())))
  assertTrue(estado.podeSalvarEvento)
  assertEquals("Endereço manual",formulario.local)
  assertEquals("Fundos",formulario.detalhesLocal)
 }

 @Test fun consultaAtualTerminaEmSucessoEIdleNaoAceitaResposta() {
  val loading=CepUiState.Loading("60000000",1)
  val sucesso=concluirConsultaCep(loading,loading,Result.success("Rua A, Centro, Fortaleza, CE"))
  assertEquals(CepUiState.Success("60000000","Rua A, Centro, Fortaleza, CE",1),sucesso)
  assertEquals(CepUiState.Idle,concluirConsultaCep(CepUiState.Idle,loading,Result.success("Antigo")))
 }
 @Test fun erroPreservaConteudoDaTelaEPermiteNovaConsulta() {
  val loading=CepUiState.Loading("60000000",1)
  val dados=EventosSnapshot(itens=listOf(EventoItem(Evento(id="e",local="Endereço manual",detalhesLocal="Número 42"))),carregando=false)
  val estado=EventosUiState(dados=dados,cep=loading)
  val erro=estado.copy(cep=concluirConsultaCep(estado.cep,loading,Result.failure(IOException("offline"))))
  assertTrue(erro.cep is CepUiState.Error)
  assertSame(dados,erro.dados)
  assertEquals("Endereço manual",erro.dados.itens.single().evento.local)
  assertEquals("Número 42",erro.dados.itens.single().evento.detalhesLocal)
  val nova=CepUiState.Loading("60000001",2)
  assertTrue(concluirConsultaCep(nova,nova,Result.success("Novo endereço")) is CepUiState.Success)
 }
 @Test fun consultaAntigaNaoSubstituiNemMesmoCepRepetido() {
  val antiga=CepUiState.Loading("60000000",1)
  val atual=CepUiState.Loading("60000000",3)
  assertSame(atual,concluirConsultaCep(atual,antiga,Result.success("Resposta antiga")))
  assertSame(atual,concluirConsultaCep(atual,antiga,Result.failure(IOException())))
 }
 @Test fun cancelamentoNaoViraErroDeNegocio() {
  val consulta=CepUiState.Loading("60000000",1)
  assertThrows(CancellationException::class.java) {
   concluirConsultaCep(consulta,consulta,Result.failure(CancellationException()))
  }
 }
}
