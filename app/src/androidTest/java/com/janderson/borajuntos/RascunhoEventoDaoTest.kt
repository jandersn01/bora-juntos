package com.janderson.borajuntos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.janderson.borajuntos.data.local.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RascunhoEventoDaoTest {
 private lateinit var context: Context
 private lateinit var database: BoraJuntosDatabase
 private lateinit var nome: String
 private fun abrir()=Room.databaseBuilder(context,BoraJuntosDatabase::class.java,nome).build()
 @Before fun preparar() {
  context=ApplicationProvider.getApplicationContext()
  nome="teste-rascunhos-"+UUID.randomUUID()+".db"
  database=abrir()
 }
 @After fun limpar() {
  database.close()
  context.deleteDatabase(nome) // Apenas o banco isolado deste teste.
 }
 @Test fun crudRealIsolaMesmoIdPorUid()=runBlocking {
  val dao=database.rascunhoEventoDao()
  val id=UUID.randomUUID().toString()
  val a=RascunhoEventoEntity(usuarioId="uid-A",id=id,titulo="",atualizadoEm=10)
  dao.salvar(a)
  assertNull(dao.obter("uid-B",id))
  assertTrue(dao.observar("uid-B").first().isEmpty())
  dao.salvar(a.copy(usuarioId="uid-B",titulo="B"))
  dao.salvar(a.copy(titulo="A editado",cep="58000000",detalhesLocal="Fundos",atualizadoEm=20))
  assertEquals("A editado",dao.observar("uid-A").first().single().titulo)
  assertEquals("B",dao.obter("uid-B",id)?.titulo)
  assertNull(dao.obter("uid-A",id)?.inicio)
  assertEquals(1,dao.excluir("uid-A",id))
  assertTrue(dao.observar("uid-A").first().isEmpty())
  assertNotNull(dao.obter("uid-B",id))
  assertEquals(0,dao.excluir("uid-A",id))
 }
 @Test fun arquivoPersisteCamposIncompletosAoFecharEReabrir()=runBlocking {
  val id=UUID.randomUUID().toString()
  val registro=RascunhoEventoEntity(usuarioId="uid-A",id=id,titulo="Incompleto",tipo="Churrasco",
   cep="58000000",local="Manual",detalhesLocal="Número 42",inicio=null,fim=21000,
   horaInicio=null,horaFim=60,atualizadoEm=1234)
  database.rascunhoEventoDao().salvar(registro)
  database.close()
  database=abrir()
  assertEquals(registro,database.rascunhoEventoDao().obter("uid-A",id))
  assertTrue(database.rascunhoEventoDao().observar("uid-B").first().isEmpty())
  database.rascunhoEventoDao().excluir("uid-A",id)
  database.close()
  database=abrir()
  assertNull(database.rascunhoEventoDao().obter("uid-A",id))
 }
}
