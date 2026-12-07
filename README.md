# Bora Juntos

Aplicativo acadêmico Android em Kotlin, Jetpack Compose e Material 3. Firebase Authentication/Firestore atendem contas e eventos compartilhados; Retrofit consulta ViaCEP; Room guarda rascunhos privados no aparelho. Sem dados de demonstração no APK.

## Funcionalidades
Cadastro/login/logout e sessão; eventos com CRUD, busca/filtros, endereço/detalhes, datas/horários opcionais e capa por URL HTTPS; convites por código/presença; votações, tarefas, roteiro e despesas em centavos. Capa ausente/erro mostra área neutra. Sem Pix ou quitação simulada.
Datas são dias de calendário, horários são minutos do dia. Para reduzir limites de evento com atividades, remova primeiro as atividades do roteiro. Gastos usam Long/BigDecimal, participantes fixados por despesa, resto por UID estável e saldos cuja soma é zero; novos membros não alteram gastos anteriores.

## Ambiente e build
Use Android Studio compatível com AGP 9.5.1, SDK 37, API mínima 26 e o JDK configurado em gradle/gradle-daemon-jvm.properties. Configure o SDK local no IDE/local.properties, sem versionar o arquivo.
Preservados Kotlin 2.2.10, Compose e Firebase BoM 34.7.0. Dependências adicionais: Koin 4.1.1, Room 2.8.4 e KSP 2.3.10; versões em gradle/libs.versions.toml. Não aplicar kotlin-android/KAPT neste projeto com Kotlin integrado.

Windows:
```powershell
.\gradlew.bat :app:assembleDebug
```
POSIX: `./gradlew :app:assembleDebug`.
APK debug: [app-debug.apk](app/build/outputs/apk/debug/app-debug.apk), gerado localmente e ignorado pelo Git. Não é release nem distribuição em loja. Execute Sync Now se solicitado e Run para instalar; compilar sozinho não executa o app.

## Configuração Firebase local
1. Use o projeto Firebase existente bora-juntos ou configure projeto próprio, com app Android de pacote com.janderson.borajuntos.
2. Obtenha a configuração real desse app no Console Firebase e coloque em app/google-services.json. Arquivo local/ignorado; não inventar nem versionar configuração/credenciais.
3. Habilite Authentication > Sign-in method > E-mail/senha e crie Firestore (default), se ainda necessário.
4. Publique firestore.rules em Firestore Database > Rules > Publish. Não habilite modo teste. Consultas atuais não requerem índice composto adicional.

Alternativa CLI para regras: `npx -y firebase-tools@latest login` e `npx -y firebase-tools@latest deploy --only firestore:rules --project bora-juntos`.
Para obter configuração do app: `npx -y firebase-tools@latest apps:sdkconfig ANDROID <APP_ID_ANDROID> --project bora-juntos`; salve a configuração retornada localmente em app/google-services.json.
Não incluir service account/Admin SDK, chaves privadas, senhas ou tokens. Configuração cliente não substitui autorização por regras. A versão das regras publicada no console não foi verificada nesta entrega; nenhum deploy/faturamento foi executado.

## Koin e organização
BoraJuntosApplication, registrada em android:name no Manifest, inicia startKoin uma vez com androidContext e appModules.
di/AppModules.kt registra FirebaseAuth/Firestore, ViaCep, banco/DAO/repositórios como single e os quatro ViewModels como viewModel. Construtores recebem dependências por get; sessão/evento entram por parametersOf com argumentos tipados.
MainActivity obtém Auth no owner da Activity. EventosNavigation usa chaves por UID e backStackEntry/UID/evento para organização. Parâmetros só atuam na criação de uma instância. Coletas/listeners são cancelados ao sair; telas renderizam UiState por StateFlow de leitura e ciclo de vida.

## Room, rascunhos e schemas
Novo evento permite Salvar rascunho incompleto; Meus rascunhos lista/abre/edita/exclui dados reais somente no aparelho. Não publica automaticamente.
Entity/DAO/Database ficam em data/local; repository protege proprietário e mapeamentos; RascunhosViewModel coordena operações. Chave composta usuarioId+UUID e SQL filtrado por UID isolam contas. Room não oferece criptografia automática; banco e WAL/SHM são excluídos de backup/transferência.
Koin fornece uma instância de BoraJuntosDatabase com applicationContext. Sem allowMainThreadQueries nem fallbackToDestructiveMigration. Room compiler é processado por KSP; Koin DSL não usa processador.
Schema versão 1: [1.json](app/schemas/com.janderson.borajuntos.data.local.BoraJuntosDatabase/1.json), gerado pelo plugin Room em app/schemas. Versionar schemas e criar migrações ao modificar o banco; não editar schema gerado para mascarar mudança.

Publicar exige formulário completo e conexão. Snapshot/UUID são persistidos antes da rede; retry mantém o mesmo ID. Evento próprio já criado é confirmado sem sobrescrever alterações compartilhadas. O rascunho só é removido após confirmação remota; falha de limpeza local é informada e permite retomada. Não existe transação distribuída ou sincronização automática Room/Firestore.
CRUD local funciona após carregar sessão/perfil conectado e então desligar rede. AuthRepository lê perfil com Source.SERVER: não há promessa de login novo/abertura completa offline. Para persistência, reabra conectado.

## API e segurança
ViaCEP usa HTTPS, baseUrl https://viacep.com.br/, oito dígitos e tratamento de CEP inexistente/HTTP/rede. Endereço é editável e falhas não apagam campos. Consulta antiga é descartada; salvar aguarda aplicação da resposta.
Listeners Firestore mantêm dados compartilhados; cache/escritas pendentes são identificados. Transações precisam de conexão. Regras restringem leitura a membros, administração ao organizador, presença/voto ao próprio UID e ações conforme papel/estado do evento. Exclusão limpa dependentes em lotes e permite retomar falha parcial sem falso sucesso.

## Testes
Build e unitários direcionados:
```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest --tests com.janderson.borajuntos.CalculoGastosTest --tests com.janderson.borajuntos.CepUiStateTest --tests com.janderson.borajuntos.KoinModulesTest --tests com.janderson.borajuntos.PublicacaoRascunhoTest --console=plain
```
Room instrumentado, com dispositivo/emulador:
```powershell
.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.janderson.borajuntos.RascunhoEventoDaoTest
```
Regras locais, quando necessário: Node compatível, Java para Emulator Suite e `npm ci`; por exemplo:
`npx -y firebase-tools@latest emulators:exec --only firestore --project demo-bora-juntos "node --test tests/gastos.rules.test.cjs"`.
Ao combinar arquivos em tests/, use `node --test --test-concurrency=1`, pois compartilham banco de teste. Somente testes isolados usam dados sintéticos/substitutos; o app continua apontando ao Firebase real.

## Resultados e limites da verificação
PASSOU: assembleDebug/assembleDebugAndroidTest; 19 unitários (4 cálculo, 6 CEP, 4 DI, 5 publicação controlada); 2 testes instrumentados SQLite de CRUD/Flow/UID/persistência.
PASSOU no emulador: rascunho criar/editar/ler/excluir, edição/leitura em modo avião e persistência após Force stop/reabertura conectada; sessão restaurada e recuperação de timeout de perfil; busca/filtros; CEP real e validação mantendo campos; abertura das telas colaborativas, participantes e despesas existentes.
A navegação de leitura não comprova mutações nem sincronização entre contas. NÃO EXECUTADO nesta validação: login por senha/segunda conta; mutações compartilhadas de eventos/convites/presença/votos/tarefas/roteiro/gastos; publicação real com falha controlada; verificação das regras publicadas. Regras locais não foram alteradas nem seus testes repetidos por rotina.

Aceite manual restante: usar duas contas/dados descartáveis autorizados para login, CRUD/encerramento/exclusão de evento, ingresso e presença/voto/tarefa/roteiro/gasto sincronizados, negação de terceira conta e publicação real sem perda/duplicação. Não usar dados reais existentes como massa destrutiva de teste.
