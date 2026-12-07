package com.janderson.borajuntos

import androidx.lifecycle.ViewModelStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.janderson.borajuntos.data.remote.ViaCep
import com.janderson.borajuntos.data.local.RascunhoEventoDao
import com.janderson.borajuntos.data.repository.*
import com.janderson.borajuntos.di.*
import com.janderson.borajuntos.ui.viewmodel.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.koin.core.KoinApplication
import org.koin.core.error.InstanceCreationException
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.mockito.Mockito.*

class KoinModulesTest {
 private lateinit var app: KoinApplication
 private lateinit var auth: FirebaseAuth
 private lateinit var firestore: FirebaseFirestore
 private lateinit var dao: RascunhoEventoDao
 private val store=ViewModelStore()

 @Before fun preparar() {
  auth=mock(FirebaseAuth::class.java)
  firestore=mock(FirebaseFirestore::class.java)
  dao=mock(RascunhoEventoDao::class.java)
  // Sobrescreve somente as fontes externas antes de resolver qualquer definição.
  // Os repositórios e ViewModels abaixo são os reais, sem FirebaseApp de produção.
  app=koinApplication {
   allowOverride(true)
   modules(appModules)
   modules(module {
    single<FirebaseAuth> {auth}
    single<FirebaseFirestore> {firestore}
    single<RascunhoEventoDao> {dao}
   })
  }
 }
 @After fun encerrar() {
  store.clear()
  if(::app.isInitialized) app.close()
 }

 @Test fun clientesERepositoriosSaoCompartilhadosSemOperacoesRemotas() {
  val koin=app.koin
  assertSame(auth,koin.get<FirebaseAuth>())
  assertSame(firestore,koin.get<FirebaseFirestore>())
  assertSame(koin.get<ViaCep>(),koin.get<ViaCep>())
  assertSame(koin.get<AuthRepository>(),koin.get<AuthRepository>())
  assertSame(koin.get<EventoRepository>(),koin.get<EventoRepository>())
  assertSame(koin.get<OrganizacaoRepository>(),koin.get<OrganizacaoRepository>())
  assertSame(koin.get<RascunhoEventoRepository>(),koin.get<RascunhoEventoRepository>())
  assertSame(dao,koin.get<RascunhoEventoDao>())
  verifyNoInteractions(auth,firestore)
 }
 @Test fun authRecebeRepositorioEListenerEDevolvidoAoEncerrarOwner() {
  val vm=app.koin.get<AuthViewModel>()
  store.put("auth",vm)
  val listener=mockingDetails(auth).invocations.single().arguments.single() as FirebaseAuth.AuthStateListener
  verify(auth).addAuthStateListener(listener)
  store.clear()
  verify(auth).removeAuthStateListener(listener)
  verifyNoMoreInteractions(auth)
  verifyNoInteractions(firestore)
 }
 @Test fun viewModelsSaoCriadosComParametrosTipadosSemVirarSingletons() {
  val koin=app.koin
  val eventosA=koin.get<EventosViewModel> {parametersOf(SessaoEventos("ana","Ana"))}
  val eventosB=koin.get<EventosViewModel> {parametersOf(SessaoEventos("bruno","Bruno"))}
  assertNotSame(eventosA,eventosB)
  assertNotSame(eventosA.state,eventosB.state)
  val orgA=koin.get<OrganizacaoViewModel> {parametersOf(OrganizacaoParametros("evento-A","ana"))}
  val orgB=koin.get<OrganizacaoViewModel> {parametersOf(OrganizacaoParametros("evento-B","bruno"))}
  val orgOutroEvento=koin.get<OrganizacaoViewModel> {parametersOf(OrganizacaoParametros("evento-C","ana"))}
  assertEquals("ana",orgA.uid)
  assertEquals("bruno",orgB.uid)
  assertNotSame(orgA,orgOutroEvento)
  assertNotSame(orgA.state,orgB.state)
  val rascunhosA=koin.get<RascunhosViewModel> {parametersOf(SessaoEventos("ana","Ana"))}
  val rascunhosB=koin.get<RascunhosViewModel> {parametersOf(SessaoEventos("bruno","Bruno"))}
  assertNotSame(rascunhosA,rascunhosB)
  assertNotSame(rascunhosA.state,rascunhosB.state)
  verifyNoInteractions(auth,firestore)
 }
 @Test fun parametrosObrigatoriosNaoSaoSubstituidosPorSessaoSingleton() {
  assertThrows(InstanceCreationException::class.java) {app.koin.get<EventosViewModel>()}
  assertThrows(InstanceCreationException::class.java) {app.koin.get<OrganizacaoViewModel>()}
  assertThrows(InstanceCreationException::class.java) {app.koin.get<RascunhosViewModel>()}
  verifyNoInteractions(auth,firestore)
 }
}
