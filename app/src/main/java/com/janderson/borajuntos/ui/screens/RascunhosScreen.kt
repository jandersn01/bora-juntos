package com.janderson.borajuntos.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.janderson.borajuntos.ui.viewmodel.RascunhosUiState

@Composable
fun RascunhosScreen(state: RascunhosUiState,abrir: (String)->Unit,excluir: (String)->Unit,
 retry: ()->Unit,voltar: ()->Unit) {
 var confirmar by rememberSaveable {mutableStateOf<String?>(null)}
 LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item {
   TextButton(onClick=voltar,enabled=!state.gravando) {Text("Voltar")}
   Text("Meus rascunhos",style=MaterialTheme.typography.headlineMedium)
   Text("Privados e somente neste aparelho. Não sincronizam com outros participantes.")
   if(state.carregando || state.gravando) CircularProgressIndicator()
   state.erro?.let {Text(it,color=MaterialTheme.colorScheme.error);TextButton(onClick=retry) {Text("Tentar novamente")}}
   state.aviso?.let {Text(it)}
   if(!state.carregando && state.itens.isEmpty()) Text("Nenhum rascunho salvo neste aparelho.")
  }
  items(state.itens,key={it.id}) {rascunho->
   Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp)) {
     Text(rascunho.titulo.ifBlank {"Sem título"},style=MaterialTheme.typography.titleLarge)
     Text(when {rascunho.publicado->"Publicado; limpeza local pendente"
      rascunho.publicacaoIniciada->"Publicação pendente de confirmação"
      else->"Rascunho local; pode estar incompleto"})
     TextButton(onClick={abrir(rascunho.id)},enabled=!state.gravando) {Text("Abrir / continuar")}
     TextButton(onClick={confirmar=rascunho.id},enabled=!state.gravando) {Text("Excluir rascunho")}
    }
   }
  }
 }
 if(confirmar!=null) AlertDialog(onDismissRequest={confirmar=null},title={Text("Excluir rascunho local?")},
  text={Text("Remove somente este rascunho do aparelho. Um evento já publicado não será excluído.")},
  confirmButton={TextButton(onClick={val id=confirmar!!;confirmar=null;excluir(id)}) {Text("Excluir")}},
  dismissButton={TextButton(onClick={confirmar=null}) {Text("Manter")}})
}
