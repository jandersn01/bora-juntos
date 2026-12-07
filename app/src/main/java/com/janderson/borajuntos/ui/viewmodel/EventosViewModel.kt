package com.janderson.borajuntos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.janderson.borajuntos.data.repository.*
import com.janderson.borajuntos.data.remote.ViaCep
import com.janderson.borajuntos.model.Evento
import com.janderson.borajuntos.model.Convite
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import retrofit2.HttpException
import java.io.IOException

data class EventosUiState(val dados: EventosSnapshot=EventosSnapshot(),val erro: String?=null,
 val gravando: Boolean=false,val salvo: String?=null,val cep: CepUiState=CepUiState.Idle,
 val convites: List<Convite> = emptyList(),val eventoIngresso: String?=null) {
 // Success ainda aguarda a View aplicar o endereço antes de consumir o resultado.
 val podeSalvarEvento: Boolean
  get() = !gravando && cep !is CepUiState.Loading && cep !is CepUiState.Success
}
class EventosViewModel(private val repo: EventoRepository,private val cep: ViaCep,
 private val uid: String,private val nome: String): ViewModel() {
 private val _state=MutableStateFlow(EventosUiState())
 val state=_state.asStateFlow()
 private var listener: Job?=null
 private var cepJob: Job?=null
 private var cepGeracao=0L
 fun iniciar() {
  listener?.cancel(); _state.update { it.copy(dados=EventosSnapshot(),erro=null) }
  listener=viewModelScope.launch {
   try { repo.observar(uid).collect { dados -> _state.update { it.copy(dados=dados) } } }
   catch(e: CancellationException) { throw e }
   catch(e: Exception) { _state.update { it.copy(dados=EventosSnapshot(carregando=false),erro=mensagemEvento(e)) } }
  }
 }
 fun parar() { listener?.cancel(); alterarCep(); _state.value=EventosUiState() }
 fun limparResultado() { alterarCep(); _state.update { it.copy(salvo=null,erro=null,convites=emptyList(),eventoIngresso=null) } }
 private fun executar(id: String,acao: suspend ()->Unit) {
  if(_state.value.gravando) return
  _state.update { it.copy(gravando=true,erro=null,salvo=null) }
  viewModelScope.launch {
   try { acao(); _state.update { it.copy(salvo=id) } }
   catch(e: CancellationException) { throw e }
   catch(e: Exception) { _state.update { it.copy(erro=mensagemEvento(e)) } }
   finally { _state.update { it.copy(gravando=false) } }
  }
 }
 // Compartilhado com o salvamento local/publicação do mesmo formulário.
 fun formularioPronto(): Boolean {
  if(_state.value.podeSalvarEvento) return true
  if(!_state.value.gravando) _state.update {it.copy(erro="Aguarde a consulta de CEP e o preenchimento do endereço antes de salvar.")}
  return false
 }
 fun salvar(e: Evento,novo: Boolean) {
  if(!formularioPronto()) return
  executar(e.id) { repo.salvar(e,uid,nome,novo) }
 }
 fun mudarStatus(id: String,status: String)=executar(id) { repo.status(id,status) }
 fun excluir(id: String)=executar("excluido") { repo.excluir(id,uid); iniciar() }
 fun alterarCep() {
  cepGeracao++; cepJob?.cancel()
  _state.update {it.copy(cep=CepUiState.Idle)}
 }
 fun consumirEndereco(resposta: CepUiState.Success) {
  _state.update {if(it.cep==resposta) it.copy(cep=CepUiState.Idle) else it}
 }
 fun buscarCep(valor: String) {
  alterarCep()
  val consulta=CepUiState.Loading(valor,cepGeracao)
  _state.update {it.copy(cep=consulta)}
  cepJob=viewModelScope.launch {
   val resultado=try {Result.success(cep.buscar(valor))}
    catch(e: CancellationException) {throw e}
    catch(e: Exception) {Result.failure(e)}
   _state.update {it.copy(cep=concluirConsultaCep(it.cep,consulta,resultado))}
  }
 }
 fun carregarConvites(id: String)=executar("convites") {
  val convites=repo.listarConvites(id); _state.update { it.copy(convites=convites) }
 }
 fun gerarConvite(id: String)=executar("convites") {
  repo.gerarConvite(id,uid)
  val convites=repo.listarConvites(id); _state.update { it.copy(convites=convites) }
 }
 fun revogarConvite(id: String,token: String)=executar("convites") {
  repo.revogarConvite(token)
  val convites=repo.listarConvites(id); _state.update { it.copy(convites=convites) }
 }
 fun entrar(codigo: String)=executar("ingresso") {
  val id=repo.entrarPorCodigo(codigo.trim(),uid,nome)
  _state.update { it.copy(eventoIngresso=id) }
 }
 fun presenca(id: String,valor: String)=executar("presenca") { repo.presenca(id,uid,valor) }
}
private fun mensagemEvento(e: Exception): String = when(e) {
 is FirebaseFirestoreException -> when(e.code) {
  FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Acesso negado. Confira participação e regras publicadas."
  FirebaseFirestoreException.Code.UNAVAILABLE -> "Sem conexão com o servidor. Tente novamente online."
  else -> "Falha no Firestore. Tente novamente."
 }
 else -> e.message ?: "Não foi possível concluir. Tente novamente."
}

sealed class CepUiState {
 data object Idle: CepUiState()
 data class Loading(val cep: String,val geracao: Long): CepUiState()
 data class Success(val cep: String,val endereco: String,val geracao: Long): CepUiState()
 data class Error(val cep: String,val mensagem: String,val geracao: Long): CepUiState()
}
// Transição pura usada pelo ViewModel; respostas de outra consulta não alteram a tela.
fun concluirConsultaCep(atual: CepUiState,consulta: CepUiState.Loading,resultado: Result<String>): CepUiState {
 resultado.exceptionOrNull()?.let {if(it is CancellationException) throw it}
 if(atual!=consulta) return atual
 return resultado.fold(
  {CepUiState.Success(consulta.cep,it,consulta.geracao)},
  {erro->CepUiState.Error(consulta.cep,when(erro) {
   is HttpException -> "Erro HTTP ${erro.code()} no ViaCEP."
   is IOException -> "Falha de rede. O endereço existente foi mantido."
   else -> erro.message ?: "Falha na consulta."
  },consulta.geracao)}
 )
}
