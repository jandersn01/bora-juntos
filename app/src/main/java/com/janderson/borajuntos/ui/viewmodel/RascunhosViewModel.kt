package com.janderson.borajuntos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.janderson.borajuntos.data.repository.RascunhoEventoRepository
import com.janderson.borajuntos.model.RascunhoEvento
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class RascunhosUiState(
 val itens: List<RascunhoEvento> = emptyList(), val carregando: Boolean = true,
 val gravando: Boolean = false, val erro: String? = null, val salvoId: String? = null,
 val publicadoId: String? = null, val aviso: String? = null
)

class RascunhosViewModel(
 private val repository: RascunhoEventoRepository, private val uid: String, private val nome: String
) : ViewModel() {
 private val _state=MutableStateFlow(RascunhosUiState())
 val state=_state.asStateFlow()
 private var coleta: Job?=null
 private var operacao: Job?=null

 fun iniciar() {
  coleta?.cancel()
  _state.update {it.copy(carregando=true,erro=null)}
  coleta=viewModelScope.launch {
   try {repository.observar(uid).collect {lista->_state.update {it.copy(itens=lista,carregando=false)}}}
   catch(e: CancellationException) {throw e}
   catch(e: Exception) {_state.update {it.copy(carregando=false,erro=e.message ?: "Falha ao ler rascunhos locais.")}}
  }
 }
 fun parar() {
  coleta?.cancel();operacao?.cancel()
  _state.value=RascunhosUiState()
 }
 fun consumirResultado() {_state.update {it.copy(salvoId=null,publicadoId=null,aviso=null,erro=null)}}
 private fun executar(acao: suspend ()->Unit) {
  if(_state.value.gravando) return
  _state.update {it.copy(gravando=true,erro=null,aviso=null,salvoId=null,publicadoId=null)}
  operacao=viewModelScope.launch {
   try {acao()}
   catch(e: TimeoutCancellationException) {_state.update {it.copy(erro="Sem confirmação do servidor no prazo. O rascunho foi mantido; reconecte e retome a publicação.")}}
   catch(e: CancellationException) {throw e}
   catch(e: Exception) {_state.update {it.copy(erro=e.message ?: "Não foi possível concluir. O rascunho foi mantido.")}}
   finally {_state.update {it.copy(gravando=false)}}
  }
 }
 fun salvar(rascunho: RascunhoEvento)=executar {
  repository.salvar(uid,rascunho)
  _state.update {it.copy(salvoId=rascunho.id,aviso="Rascunho salvo somente neste aparelho.")}
 }
 fun excluir(id: String)=executar {repository.excluir(uid,id)}
 fun publicar(rascunho: RascunhoEvento)=executar {
  val resultado=repository.publicar(uid,nome,rascunho)
  _state.update {
   if(resultado.limpezaPendente) it.copy(aviso="Evento confirmado no servidor, mas a limpeza local falhou. Retome para remover o rascunho; o mesmo evento será preservado.")
   else it.copy(publicadoId=rascunho.id)
  }
 }
 override fun onCleared() {coleta?.cancel();operacao?.cancel()}
}
