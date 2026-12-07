package com.janderson.borajuntos.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.janderson.borajuntos.data.remote.ViaCep
import com.janderson.borajuntos.data.repository.AuthRepository
import com.janderson.borajuntos.data.repository.EventoRepository
import com.janderson.borajuntos.data.repository.OrganizacaoRepository
import com.janderson.borajuntos.ui.viewmodel.AuthViewModel
import com.janderson.borajuntos.ui.viewmodel.EventosViewModel
import com.janderson.borajuntos.ui.viewmodel.OrganizacaoViewModel
import androidx.room.Room
import com.janderson.borajuntos.data.local.*
import com.janderson.borajuntos.data.repository.RascunhoEventoRepository
import com.janderson.borajuntos.ui.viewmodel.RascunhosViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

// Tipos distintos evitam resolver UID, nome e eventoId como Strings intercambiáveis.
data class SessaoEventos(val uid: String, val nome: String)
data class OrganizacaoParametros(val eventoId: String, val uid: String)

val firebaseModule = module {
 single { FirebaseAuth.getInstance() }
 single { FirebaseFirestore.getInstance() }
}
val localModule = module {
 single {
  Room.databaseBuilder(androidContext().applicationContext, BoraJuntosDatabase::class.java, NOME_BANCO_RASCUNHOS).build()
 }
 single {get<BoraJuntosDatabase>().rascunhoEventoDao()}
 single {
  val eventos=get<EventoRepository>()
  RascunhoEventoRepository(get(),eventos::publicarRascunho)
 }
}
val repositoryModule = module {
 single { ViaCep() }
 single { AuthRepository(get(), get()) }
 single { EventoRepository(get()) }
 single { OrganizacaoRepository(get()) }
}
val viewModelModule = module {
 viewModel { AuthViewModel(get()) }
 viewModel { (sessao: SessaoEventos) -> RascunhosViewModel(get(),sessao.uid,sessao.nome) }
 viewModel { (sessao: SessaoEventos) ->
  EventosViewModel(get(), get(), sessao.uid, sessao.nome)
 }
 viewModel { (parametros: OrganizacaoParametros) ->
  OrganizacaoViewModel(get(), parametros.eventoId, parametros.uid)
 }
}
val appModules = listOf(firebaseModule, localModule, repositoryModule, viewModelModule)
