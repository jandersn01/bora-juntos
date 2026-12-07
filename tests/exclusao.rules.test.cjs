// Exclusão em ambiente isolado: todos os comandos sob teste usam cliente autenticado.
const {readFileSync}=require('node:fs');
const assert=require('node:assert/strict');
const {test,before,after,beforeEach}=require('node:test');
const {initializeTestEnvironment,assertSucceeds,assertFails}=require('@firebase/rules-unit-testing');
const {doc,setDoc,getDoc,getDocs,collection,updateDoc,deleteDoc,writeBatch,query,limit,runTransaction}=require('firebase/firestore');
const fonte=readFileSync('app/src/main/java/com/janderson/borajuntos/data/repository/EventoRepository.kt','utf8');
const constante=nome=>Number(fonte.match(new RegExp('const val '+nome+' = (\\d+)'))?.[1]);
const pares=constante('MAX_PARES_POR_LOTE_EXCLUSAO');
const documentos=constante('MAX_DOCUMENTOS_POR_LOTE_EXCLUSAO');
const membros=['ana',...Array.from({length:20},(_,i)=>'membro'+i)];
const tokens=Array.from({length:20},(_,i)=>(i+1).toString(16).padStart(64,'0'));
let env;
const cliente=(uid='ana')=>env.authenticatedContext(uid).firestore();
before(async()=>{
 env=await initializeTestEnvironment({projectId:'demo-bora-juntos',firestore:{
  rules:readFileSync('firestore.rules','utf8'),host:'127.0.0.1',port:8080}});
 assert.ok(pares>0 && pares*8<=20);
 assert.ok(documentos>0 && documentos*5<=20);
 assert.ok(fonte.includes('.chunked(MAX_PARES_POR_LOTE_EXCLUSAO)'));
 assert.ok(fonte.includes('ref.limit(MAX_DOCUMENTOS_POR_LOTE_EXCLUSAO.toLong())'));
});
beforeEach(async()=>{
 await env.clearFirestore();
 // Somente montagem/inspeção da fixture ignora regras. A exclusão nunca usa este contexto.
 await env.withSecurityRulesDisabled(async c=>{
  const d=c.firestore(),b=writeBatch(d);
  b.set(doc(d,'eventos/e'),{organizadorId:'ana',titulo:'Teste isolado',tipo:'Encontro',local:'Local de teste',
   inicio:21000,fim:21001,descricao:'',capaUrl:'',status:'ativo',roteiroQuantidade:9,roteiroAlteracaoId:'r8'});
  for(const uid of membros) {
   b.set(doc(d,'usuarios/'+uid),{uid,nome:uid,email:uid+'@example.com'});
   b.set(doc(d,'usuarios/'+uid+'/eventos/e'),{eventoId:'e'});
   b.set(doc(d,'eventos/e/participantes/'+uid),{uid,nome:uid,papel:uid==='ana'?'organizador':'membro',presenca:'vou'});
  }
  for(const token of tokens) {
   b.set(doc(d,'convites/'+token),{eventoId:'e',organizadorId:'ana',ativo:true});
   b.set(doc(d,'eventos/e/convites/'+token),{token});
  }
  b.set(doc(d,'eventos/e/enquetes/p'),{pergunta:'Quando?',opcoes:['A','B'],autorId:'ana',aberta:true});
  for(const uid of membros)b.set(doc(d,'eventos/e/enquetes/p/votos/'+uid),{opcao:0});
  b.set(doc(d,'eventos/e/controle/membrosGastos'),{uids:membros,ultimoUid:membros.at(-1)});
  for(let i=0;i<9;i++) {
   b.set(doc(d,'eventos/e/gastos/g'+i),{descricao:'Despesa',valorCentavos:100,pagadorId:'ana',participantes:membros,autorId:'ana'});
   b.set(doc(d,'eventos/e/tarefas/t'+i),{descricao:'Tarefa',responsavelId:'ana',autorId:'ana',concluida:false});
   b.set(doc(d,'eventos/e/roteiro/r'+i),{descricao:'Atividade',dia:21000,hora:600,autorId:'ana'});
  }
  await b.commit();
 });
});
after(async()=>{if(env)await env.cleanup()});
// Contrato de EventoRepository.excluir reproduzido pelo SDK JS, com os limites lidos do Kotlin.
// Não substitui a execução do repositório Android em dispositivo.
async function excluir(d,aposLote=()=>{}) {
 const evento=doc(d,'eventos/e');
 await runTransaction(d,async tx=>{
  assert.equal((await tx.get(evento)).data().organizadorId,'ana');
  tx.update(evento,{status:'excluindo'});
 });
 async function lotes(docs,tamanho,caminhos,etapa) {
  for(let i=0;i<docs.length;i+=tamanho) {
   const b=writeBatch(d),grupo=docs.slice(i,i+tamanho);
   for(const item of grupo)for(const ref of caminhos(item))b.delete(ref);
   await b.commit();
   await aposLote(etapa);
  }
 }
 async function limpar(caminho) {
  while(true) {
   const docs=(await getDocs(query(collection(d,caminho),limit(documentos)))).docs;
   if(!docs.length)return;
   await lotes(docs,documentos,x=>[x.ref],caminho);
  }
 }
 await lotes((await getDocs(collection(d,'eventos/e/convites'))).docs,pares,
  x=>[x.ref,doc(d,'convites/'+x.id)],'convites');
 for(const p of (await getDocs(collection(d,'eventos/e/enquetes'))).docs) {
  await limpar(p.ref.path+'/votos');await deleteDoc(p.ref);
 }
 await limpar('eventos/e/gastos');
 await deleteDoc(doc(d,'eventos/e/controle/membrosGastos'));
 await limpar('eventos/e/tarefas');await limpar('eventos/e/roteiro');
 await lotes((await getDocs(collection(d,'eventos/e/participantes'))).docs.filter(x=>x.id!=='ana'),pares,
  x=>[x.ref,doc(d,'usuarios/'+x.id+'/eventos/e')],'participantes');
 const b=writeBatch(d);
 b.delete(doc(d,'eventos/e/participantes/ana'));b.delete(doc(d,'usuarios/ana/eventos/e'));b.delete(evento);
 await b.commit();
}
async function conferirLimpeza() {
 await env.withSecurityRulesDisabled(async c=>{
  const d=c.firestore();
  assert.equal((await getDoc(doc(d,'eventos/e'))).exists(),false);
  for(const caminho of ['participantes','convites','enquetes','gastos','controle','tarefas','roteiro'])
   assert.equal((await getDocs(collection(d,'eventos/e/'+caminho))).empty,true,caminho);
  assert.equal((await getDocs(collection(d,'eventos/e/enquetes/p/votos'))).empty,true);
  for(const token of tokens)assert.equal((await getDoc(doc(d,'convites/'+token))).exists(),false);
  for(const uid of membros) {
   assert.equal((await getDoc(doc(d,'usuarios/'+uid+'/eventos/e'))).exists(),false);
   assert.equal((await getDoc(doc(d,'usuarios/'+uid))).exists(),true,'perfil preservado');
  }
 });
}
test('21 participantes, 20 convites e todos os dependentes são excluídos com regras habilitadas',async()=>{
 await assertSucceeds(excluir(cliente()));
 await conferirLimpeza();
});
for(const etapa of ['convites','participantes'])test('interrupção após lote de '+etapa+' permite retomar sem órfãos',async()=>{
 const d=cliente();let interrompeu=false;
 await assert.rejects(excluir(d,atual=>{
  if(atual===etapa&&!interrompeu){interrompeu=true;throw new Error('Interrupção controlada');}
 }),/Interrupção controlada/);
 assert.equal(interrompeu,true);
 assert.equal((await getDoc(doc(d,'eventos/e'))).data().status,'excluindo');
 assert.equal((await getDoc(doc(d,'eventos/e/participantes/ana'))).exists(),true);
 assert.equal((await getDoc(doc(d,'usuarios/ana/eventos/e'))).exists(),true);
 // Par incompleto não aparece nem após interrupção.
 await env.withSecurityRulesDisabled(async c=>{
  const d=c.firestore();
  for(const token of tokens)assert.equal((await getDoc(doc(d,'convites/'+token))).exists(),
   (await getDoc(doc(d,'eventos/e/convites/'+token))).exists());
  for(const uid of membros)assert.equal((await getDoc(doc(d,'eventos/e/participantes/'+uid))).exists(),
   (await getDoc(doc(d,'usuarios/'+uid+'/eventos/e'))).exists());
 });
 await assertSucceeds(excluir(d));await conferirLimpeza();
});
test('pares isolados e exclusão por membro continuam negados',async()=>{
 const d=cliente();
 await assertSucceeds(updateDoc(doc(d,'eventos/e'),{status:'excluindo'}));
 await assertFails(deleteDoc(doc(d,'convites/'+tokens[0])));
 await assertFails(deleteDoc(doc(d,'eventos/e/convites/'+tokens[0])));
 await assertFails(deleteDoc(doc(d,'eventos/e/participantes/membro0')));
 await assertFails(deleteDoc(doc(d,'usuarios/membro0/eventos/e')));
 const m=cliente('membro0'),b=writeBatch(m);
 b.delete(doc(m,'eventos/e/participantes/membro0'));b.delete(doc(m,'usuarios/membro0/eventos/e'));
 await assertFails(b.commit());
 await assertFails(deleteDoc(doc(d,'eventos/e/participantes/ana')));
});
