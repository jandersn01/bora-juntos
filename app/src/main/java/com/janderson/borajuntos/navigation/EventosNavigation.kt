package com.janderson.borajuntos.navigation

import com.janderson.borajuntos.ui.viewmodel.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.janderson.borajuntos.di.SessaoEventos
import com.janderson.borajuntos.di.OrganizacaoParametros
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import com.janderson.borajuntos.ui.screens.*

@Composable
fun EventosNavigation(uid: String,nome: String,email: String,sair: ()->Unit) {
 // Owner atual preservado; parâmetros só são usados na criação, por isso a chave inclui UID.
 val vm: EventosViewModel=koinViewModel(key="eventos-"+uid) {
  parametersOf(SessaoEventos(uid,nome))
 }
 DisposableEffect(vm) {vm.iniciar();onDispose {vm.parar()}}
 val state by vm.state.collectAsStateWithLifecycle()
 val rascunhos: RascunhosViewModel=koinViewModel(key="rascunhos-"+uid) {parametersOf(SessaoEventos(uid,nome))}
 DisposableEffect(rascunhos) {rascunhos.iniciar();onDispose {rascunhos.parar()}}
 val rascunhosState by rascunhos.state.collectAsStateWithLifecycle()
 val nav=rememberNavController()
 val entry by nav.currentBackStackEntryAsState()
 val rota=entry?.destination?.route
 LaunchedEffect(rascunhosState.publicadoId) {
  if(rascunhosState.publicadoId!=null) {
   rascunhos.consumirResultado()
   if(rota=="novo" || rota=="rascunho/{id}") nav.popBackStack()
  }
 }
 BackHandler(enabled=state.gravando || rascunhosState.gravando) {}
 Column {
  if(rota in listOf("inicio","eventos")) TextButton(enabled=!state.gravando,onClick={
   vm.limparResultado();nav.navigate("ingresso")
  }) {Text("Entrar por código")}
  if(rota in listOf("inicio","eventos")) TextButton(enabled=!rascunhosState.gravando,onClick={
   vm.limparResultado();rascunhos.consumirResultado();nav.navigate("rascunhos")
  }) {Text("Meus rascunhos")}
  Box(Modifier.weight(1f)) {
   NavHost(nav,startDestination="inicio") {
    composable("inicio") {ListaEventos(state,true,nome,{vm.limparResultado();nav.navigate("novo")},{vm.limparResultado();nav.navigate("detalhes/"+it)},vm::iniciar)}
    composable("eventos") {ListaEventos(state,false,nome,{vm.limparResultado();nav.navigate("novo")},{vm.limparResultado();nav.navigate("detalhes/"+it)},vm::iniciar)}
    composable("ingresso") {EntrarPorCodigo(state,vm,{id->
     nav.navigate("detalhes/"+id) {popUpTo("ingresso") {inclusive=true}}
    },{nav.popBackStack()})}
    composable("novo") {
     FormularioEvento(null,state,vm,{nav.popBackStack()},rascunhosState=rascunhosState,rascunhosVm=rascunhos)
    }
    composable("rascunhos") {
     RascunhosScreen(rascunhosState,{id->
      vm.limparResultado();rascunhos.consumirResultado();nav.navigate("rascunho/"+id)
     },rascunhos::excluir,rascunhos::iniciar,{nav.popBackStack()})
    }
    composable("rascunho/{id}") {back->
     val id=back.arguments?.getString("id")
     val rascunho=rascunhosState.itens.find {it.id==id}
     if(rascunho!=null) key(id) {
      FormularioEvento(null,state,vm,{nav.popBackStack()},rascunho,rascunhosState,rascunhos)
     } else Page {
      Text(if(rascunhosState.carregando) "Carregando rascunho…" else "Rascunho indisponível neste aparelho.")
      rascunhosState.erro?.let {Text(it)}
      TextButton(onClick=rascunhos::iniciar) {Text("Tentar novamente")}
      TextButton(onClick={nav.popBackStack()}) {Text("Voltar")}
     }
    }
    composable("detalhes/{id}") { back ->
     val id=back.arguments?.getString("id")
     DetalhesEvento(state.dados.itens.find {it.evento.id==id},state,uid,vm,
      {vm.limparResultado();nav.navigate("editar/"+id)},{nav.popBackStack()},{secao->nav.navigate("organizacao/"+id+"/"+secao)})
    }
    composable("organizacao/{id}/{secao}") {back->
     val id=back.arguments?.getString("id").orEmpty()
     val secao=back.arguments?.getString("secao").orEmpty()
     val org: OrganizacaoViewModel=koinViewModel(
      viewModelStoreOwner=back,key="organizacao-"+uid+"-"+id
     ) {parametersOf(OrganizacaoParametros(eventoId=id,uid=uid))}
     OrganizacaoTela(state.dados.itens.find {it.evento.id==id},secao,org,{nav.popBackStack()})
    }
    composable("editar/{id}") {back ->
     val evento=state.dados.itens.find {it.evento.id==back.arguments?.getString("id")}?.evento
     if(evento!=null) FormularioEvento(evento,state,vm,{nav.popBackStack()})
     else Page {Text("Evento indisponível.");TextButton(onClick={nav.popBackStack()}) {Text("Voltar")}}
    }
    composable("perfil") {Page {
     Text("Meu perfil",style=MaterialTheme.typography.headlineMedium);Text(nome);Text(email)
     Button(onClick=sair,enabled=!state.gravando) {Text("Sair da conta")}
    }}
   }
  }
  if(rota in listOf("inicio","eventos","perfil")) NavigationBar {
   listOf("inicio" to "Início","eventos" to "Eventos","novo" to "Novo","perfil" to "Perfil").forEach { (route,label) ->
    NavigationBarItem(selected=rota==route,enabled=!state.gravando,onClick={
     vm.limparResultado();nav.navigate(route) {launchSingleTop=true;popUpTo("inicio") {saveState=true};restoreState=route!="novo"}
    },icon={Text(when(route) {"inicio"->"⌂";"novo"->"+";"perfil"->"♙";else->"▤"})},label={Text(label)})
   }
  }
 }
}
