# Teleprompter Android — Visão do Projeto

> Documento de contexto para o Claude Code. Descreve o que o app é, as decisões de stack já tomadas e as regras que devem ser seguidas ao implementar.
> Nome do app: provisório.

---

## 1. O que é

Um app de **teleprompter para Android** que exibe o roteiro do usuário em uma **janela flutuante (overlay) sobre outros apps**, posicionada perto da câmera frontal.

O usuário grava com o **app de câmera nativo do aparelho** (ou Instagram, TikTok, Google Meet etc.) enquanto lê o texto rolando no overlay.

### Princípio central
**O app não grava nada.** Quem grava é o app de câmera escolhido pelo usuário. Por isso:
- a qualidade de vídeo e áudio é 100% a do app nativo;
- o texto do overlay **não aparece no vídeo** (a câmera grava o sensor, não a tela);
- o app **não precisa** de permissão de câmera nem de microfone na fase 1.

Qualquer decisão que comprometa a qualidade da captura (gravar a tela, processar frames, interceptar áudio) está **fora de escopo**.

---

## 2. Fluxo do usuário

1. Cria ou escolhe um roteiro no app.
2. Ajusta tamanho da fonte, velocidade e espelhamento (opcional).
3. Toca em **"Iniciar teleprompter"** e escolhe **janela flutuante**.
4. O app inicia um Foreground Service que mostra a janela flutuante com o texto.
5. O usuário abre o app de câmera e grava normalmente.
6. Controla o texto pela própria janela: play/pause, velocidade +/−, arrastar, redimensionar, fechar.

Alternativa (**modo tela cheia**, Fase 2.5): o celular fica fixo só como teleprompter (por exemplo, embaixo de um vidro refletor) e outra câmera grava. O texto ocupa a tela inteira do próprio app, sem overlay.

---

## 3. Stack definida

| Área | Escolha | Observação |
|---|---|---|
| Linguagem | **Kotlin** | 100% Kotlin, sem Java |
| UI | **Jetpack Compose** (Material 3) | Também dentro do overlay, via `ComposeView` |
| Overlay | **Foreground Service + `WindowManager`** | Janela `TYPE_APPLICATION_OVERLAY` |
| Arquitetura | **MVVM + UDF** (state/events) | `ViewModel` + `StateFlow` |
| Assincronia | **Coroutines + Flow** | |
| Persistência de roteiros | **Room** | |
| Preferências | **DataStore (Preferences)** | Fonte, velocidade, posição/tamanho do overlay etc. |
| Injeção de dependência | **Hilt** | |
| Navegação | **Navigation Compose** | |
| Build | Gradle Kotlin DSL + Version Catalog (`libs.versions.toml`) | |
| minSdk | **26** | Mínimo para `TYPE_APPLICATION_OVERLAY` |
| targetSdk / compileSdk | O mais recente exigido pela Play Store | |
| Testes | JUnit + Turbine (Flows) + Compose UI Test | |

### Notas de build (decididas na Etapa 1)
- Package / applicationId: `com.floatingteleprompter` (debug usa sufixo `.debug`, para conviver com o release no aparelho).
- **AGP 9 compila Kotlin nativamente**: não aplicar `org.jetbrains.kotlin.android` nos módulos. Ele fica só no `build.gradle.kts` raiz com `apply false`, para fixar a versão do Kotlin.
- `compileSdk` = **37.2** (exigido pelas versões atuais do AndroidX); `targetSdk` = **36** (exigência atual da Play Store). O aviso `OldTargetApi` do lint é esperado.
- Annotation processing via **KSP** (Hilt, Room). Nada de kapt.

### Por que não Flutter
- O overlay roda num Service, fora da Activity. No Flutter isso exige uma **segunda engine** só para a janela flutuante, com comunicação por mensagens: usa mais memória e é mais frágil.
- O iOS **não permite** overlay sobre outros apps, então o ganho de multiplataforma seria pequeno.
- Se o iOS entrar no plano, o caminho avaliado será **Kotlin Multiplatform / Compose Multiplatform**, com um modo de câmera própria no iOS.

---

## 4. Arquitetura

```
app/
└─ src/main/java/<package>/
   ├─ ui/
   │  ├─ scripts/        # lista e editor de roteiros
   │  ├─ settings/       # preferências de leitura
   │  ├─ onboarding/     # explicação + permissão de overlay
   │  ├─ fullscreen/     # modo tela cheia (tela do app, sem overlay)
   │  └─ theme/
   ├─ teleprompter/                  # compartilhado pela janela flutuante e pela tela cheia
   │  ├─ TeleprompterSession.kt      # roteiro carregado + ScrollEngine, independente de quem hospeda
   │  └─ TeleprompterReading.kt      # texto com linha de leitura, contagem, progresso e controles
   ├─ overlay/
   │  ├─ TeleprompterService.kt      # Foreground Service: cria/remove a janela
   │  ├─ OverlayWindowManager.kt     # add/update/remove view no WindowManager, drag/resize
   │  ├─ OverlayLifecycleOwner.kt    # Lifecycle/SavedState/ViewModelStore para o ComposeView
   │  └─ OverlayContent.kt           # UI Compose do overlay (texto + controles + modo ajustar)
   ├─ scroll/
   │  └─ ScrollEngine.kt             # lógica de rolagem (velocidade, pausa), testável sem UI
   ├─ data/
   │  ├─ db/                         # Room: entidades, DAO, database
   │  ├─ prefs/                      # DataStore
   │  └─ repository/
   ├─ domain/                        # modelos e casos de uso simples
   └─ di/                            # módulos Hilt
```

### Comunicação App ↔ Service
- O app inicia o service com `startForegroundService` passando o **id do roteiro**.
- O service lê o roteiro e as preferências pelos repositórios (injetados via Hilt), sem passar o texto inteiro por Intent.
- Estado de reprodução (tocando/pausado, velocidade, posição) fica em um `StateFlow` dentro do service.
- Ações da notificação (pausar, fechar) chegam ao service como Intents.

---

## 5. Regras do overlay

### Janela
- Tipo: `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY`.
- Flags base: `FLAG_NOT_FOCUSABLE` (a janela **não pode roubar o foco** do app de câmera) + `FLAG_LAYOUT_NO_LIMITS` quando necessário.
- Posição padrão: **faixa no topo da tela**, perto da câmera frontal, respeitando notch e cutout (`displayCutout`).
- Arrastável e redimensionável; posição e tamanho salvos no DataStore.
- Criada via `WindowContext` (Android 11+) com `fitInsetsTypes = 0` e cutout mode `ALWAYS`: coordenadas relativas à tela inteira. Abre por padrão logo abaixo da câmera; o usuário pode levá-la até o topo e as laterais (inclusive sobre a câmera), mas **não sobre a barra de navegação** (as alças ficam embaixo da janela e disparariam o gesto de início). Regras puras em `OverlayGeometry`.
- Mover/redimensionar no **modo ajustar** (botão ⤢): dois botões quadrados nos cantos de baixo, **recuados 48 dp das laterais da janela** (fora da faixa do gesto de voltar do Android, que tira o usuário do app de câmera), mais Restaurar/Pronto sobre o texto. Usam coordenadas **absolutas** (`MotionEvent.rawX/rawY`): coordenadas relativas à janela mudam enquanto ela se move sob o dedo.
- Fundo semitransparente configurável.

### Toques (Android 12+)
- O sistema **bloqueia toques que atravessam** overlays de outros apps.
- Consequência: a área da janela não deixa tocar no app de baixo. A janela deve ser **compacta** e nunca cobrir a área do botão de gravar.

### Foreground Service
- Obrigatório para manter o overlay vivo.
- Android 14+: declarar `foregroundServiceType="specialUse"` com a propriedade `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` no Manifest (justificativa: exibir teleprompter sobre o app de câmera).
- Notificação persistente com ações **Pausar/Retomar** e **Fechar**.

### Compose dentro do Service
- O `ComposeView` precisa de `LifecycleOwner`, `SavedStateRegistryOwner` e `ViewModelStoreOwner`. Use o `OverlayLifecycleOwner` para fornecê-los via `setViewTreeLifecycleOwner` etc.
- Remover a view do `WindowManager` e encerrar o lifecycle em `onDestroy`.

### Permissões (Manifest)
```xml
<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
```
- `SYSTEM_ALERT_WINDOW` é concedida **manualmente** pelo usuário. Verificar com `Settings.canDrawOverlays()` e levar direto à tela com `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`.
- `POST_NOTIFICATIONS` (Android 13+) pedida em runtime.

---

## 6. Rolagem

- A rolagem deve ser **suave a 60/90/120 Hz**: avançar por tempo real (delta de frame via `withFrameNanos`), nunca por passos fixos com `delay`.
- Velocidade em unidade independente de tela (ex.: linhas por minuto ou dp/s) para ficar igual em aparelhos diferentes.
- `ScrollEngine` isolado da UI e com testes unitários.
- Recursos: play/pause, velocidade +/−, voltar ao início, contagem regressiva opcional antes de começar.

---

## 7. Modelo de dados

```kotlin
@Entity
data class Script(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
)
```

Preferências de leitura (DataStore, arquivo `reading_preferences`):
- `fontSizeSp`, `scrollSpeedDpPerSecond` (velocidade em **dp/s**), `textColorArgb`, `backgroundOpacity`, `mirrored` (espelhar horizontal), `countdownSeconds`
- Tela cheia: `fullScreenFontSizeSp`, `fullScreenScrollSpeedDpPerSecond` e `fullScreenOrientation` (nome do enum `FullScreenOrientation`). Cada modo tem fonte e velocidade próprias: a sessão recebe o `TeleprompterMode` e usa `ReadingPreferences.forMode`; o resto (cor, espelhar, contagem) é compartilhado.
- Faixas válidas e padrões ficam em `ReadingPreferences`; o repositório limita os valores na escrita e na leitura.
- Os nomes das chaves ficam gravados no aparelho: renomear exige migração.

Posição/tamanho do overlay (DataStore separado, arquivo `overlay_window`):
- Em **dp**, a partir do canto superior esquerdo da tela, **separados por orientação**: `overlayPortraitX/Y/Width/Height` e `overlayLandscapeX/Y/Width/Height`.
- Salvos quando o usuário solta a alça (não a cada movimento). Ausentes = posição padrão (faixa no topo, logo abaixo da câmera).
- Sempre ajustados à área permitida antes de usar (a tela menos a barra de navegação), com tamanho mínimo de 300 × 100 dp.

---

## 8. Fases

### Fase 1 — MVP ✅ concluída
Entregue em 9 etapas (um branch/PR por etapa) e validada no Galaxy S23.
- CRUD de roteiros (Room).
- Onboarding com permissão de overlay e de notificações.
- Overlay com texto rolando, play/pause, velocidade, arrastar e redimensionar.
- Foreground Service com notificação e ações.
- Preferências de leitura persistidas, com tela de configurações (prévia ao vivo, status das permissões, restaurar posição da janela).

### Fase 1.5 — UI/UX (estilo Estúdio) ✅ concluída
Mockups: canvas "Teleprompter UI/UX" (direção A · Estúdio escolhida para todas as telas). Sempre escuro, cores Material You.
- **Linha de leitura** a ~1/3 da altura do texto: o texto começa nela (folga acima), toda linha leva o mesmo tempo para sumir depois de lida e a rolagem para com a última linha nela. Texto já lido e o próximo ficam esmaecidos.
- **Modo ajustar** (botão ⤢): botão de mover no canto inferior esquerdo e de redimensionar no direito (o canto acompanha o dedo; largura sempre centralizada), mais Restaurar/Pronto. **Nenhuma alça perto das bordas da tela**: lá o Android captura o gesto de voltar e o usuário sai do app de câmera. Área das alças excluída dos gestos do sistema como segurança. A posição é salva ao soltar uma alça e no Pronto.
- Janela: barra de progresso, play em destaque, velocidade como **multiplicador** (1,0× = 30 dp/s, passos de 0,1×), tocar no texto pausa/retoma, controles somem 2 s depois do play, vibração nos botões.
- Telas: lista em linhas (sem cartões) com duração estimada (~150 palavras/min) e busca; editor sem bordas com palavras/duração e botão Iniciar; configurações na mesma linguagem.

### Fase 2 ✅ concluída
Entregue em 3 etapas (espelhar, importar, marcadores e pausas) e validada no Galaxy S23.
- **Espelhar texto** (teleprompter físico com vidro): interruptor nas configurações; espelha o texto e a contagem da janela (os controles não).
- **Importar roteiro**: menu "Importar" na lista (colar da área de transferência, arquivo .txt) e "Compartilhar" de outros apps (texto ou arquivo). Cria o roteiro e abre no editor. Título: assunto compartilhado, nome do arquivo ou primeira linha. Arquivos UTF-8 (com ou sem BOM) ou Windows-1252; limite de 1 MB.
- **Marcadores e pausas** (texto entre colchetes):
  - `[pausa]`: a rolagem para quando a marca chega na linha de leitura e espera um toque (ou Retomar).
  - `[pausa 3s]`: para 3 s (contagem discreta) e continua sozinha.
  - Qualquer outro `[texto]`: lembrete (outra cor, itálico), não conta na duração estimada; pausas com tempo somam.
  - Editor: botões inserem `[pausa]`, `[pausa 3s]` e `[lembrete]` no cursor (o lembrete já vem selecionado para digitar por cima).

### Fase 2.5 — Modo tela cheia ✅ concluída
Entregue em 3 etapas (tela cheia básica, fonte/velocidade/orientação próprias, botões de volume) e validada no Galaxy S23.

Para quando o celular fica fixo só como teleprompter (ex.: embaixo de um vidro refletor) e outra câmera grava. É uma tela do próprio app: sem overlay, sem Foreground Service e sem permissão de sobreposição. Reaproveita a sessão, a rolagem, a linha de leitura, os marcadores e o espelhar da janela flutuante (pacote `teleprompter/`).
- **Etapa 1 — Tela cheia básica:** o ▶ da lista e o "Iniciar" do editor perguntam o modo (folha com "Janela flutuante" e "Tela cheia"). Tela imersiva (sem barras do sistema), sempre ligada, fundo preto e texto fora da área da câmera. Mesmos controles da janela (somem 2 s depois do play) e tocar no texto pausa/retoma. Sair pelo ✕ ou pelo voltar. Abrir a tela cheia fecha a janela flutuante, e sair do app pausa a leitura.
- **Etapa 2 — Ajustes do modo:** fonte própria (padrão 56 sp, de 28 a 120, passos de 4) e velocidade própria (padrão 1,5×), porque texto maior pede outra velocidade. A fonte e a orientação (Automática / Retrato / Paisagem) são ajustadas no painel "Aa" da própria tela cheia, para ver o tamanho real de longe; abrir o painel pausa a leitura. Travar a orientação evita que o celular deitado embaixo do vidro gire sozinho.
- **Etapa 3 — Botões de volume:** Volume + / Volume − mudam a velocidade (segurando, continua mudando), no próprio celular ou num controle de selfie Bluetooth, que manda as mesmas teclas. A tecla é consumida (o volume do sistema não muda) e a nova velocidade aparece nos controles, sem vibrar (o microfone da câmera poderia captar). A tela segura o foco para receber as teclas. Passador de slides, teclado e play/pausa pelo controle ficaram de fora por decisão do usuário. Só na tela cheia: a janela flutuante usa `FLAG_NOT_FOCUSABLE` e não recebe teclas.

### Fase 3 (avaliar)
- **Câmera interna com CameraX**, para quem quiser gravar dentro do app. Requisitos se for feita: bitrate alto, HEVC opcional, 30/60 fps, foco/exposição travados, suporte a microfone externo (USB-C/Bluetooth), áudio AAC 48 kHz.
- Controle remoto Bluetooth na **janela flutuante** (conflita com `FLAG_NOT_FOCUSABLE`; precisa de estudo). Na tela cheia, os botões de volume já mudam a velocidade (Fase 2.5).
- Rolagem guiada pela voz. Na janela flutuante conflita com o uso do microfone pelo app de câmera; **na tela cheia o microfone fica livre**, então é viável lá.
- iOS via Kotlin Multiplatform.

---

## 9. Fora de escopo
- Gravar a tela ou capturar o vídeo/áudio de outros apps.
- Usar `AccessibilityService` para controlar outros apps (risco de rejeição na Play Store).
- Qualquer processamento que degrade a qualidade da captura.

---

## 10. Convenções
- Código em inglês; textos da UI em **pt-BR** via `strings.xml` (preparado para i18n).
- Sem lógica de negócio em Composables; estado vem do ViewModel/Service via `StateFlow`.
  - **Exceção:** estado que alimenta `TextField` (ex.: editor de roteiro) fica em snapshot state do Compose (`mutableStateOf`) no ViewModel, porque o `TextField` precisa de atualização síncrona; com `StateFlow` o teclado pode perder caracteres ao digitar rápido.
- **Aparelho de teste:** o app é para uso pessoal e é testado só no celular do usuário: **Galaxy S23 (Android 17, câmera punch-hole)**, via adb, em retrato e paisagem. Não usamos emuladores.
- O código continua compatível com o `minSdk` 26 (checagens de versão, APIs antigas), mas versões anteriores ao Android 17 não são testadas em aparelho.
- Testes instrumentados: `./gradlew connectedDebugAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true`. Sem essa flag o AGP desinstala o app ao final e apaga os dados do aparelho.
