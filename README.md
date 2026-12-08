# SoundUP

**Mais volume. Sem limites.**

SoundUP é um app Android nativo, open source e **sem anúncios** que aplica ganho de
áudio **acima do volume máximo do sistema** usando o `LoudnessEnhancer` nativo do
Android. O controle fica na notificação: liga/desliga, escolhe o nível e fecha o
app de verdade com um toque no **X**.

<p align="center">
  <img src="branding/soundup-512.png" width="160" alt="Ícone do SoundUP" />
</p>

## Recursos

- **Boost real**: até **+100 dB** no efeito, com **30% = +30 dB** (padrão) e preset de **15% = +15 dB**.
- **Slider contínuo + presets**: arraste de 0 a 100% ou toque em 0/15/30/50/80/100.
- **Notificação completa em uma linha**: toggle, X e os seis níveis ficam
  visíveis de uma vez, sem precisar expandir o app nem a bandeja.
- **Sincronização total**: o que você escolhe no app aparece na notificação e
  vice-versa (mesma fonte de estado).
- **X encerra de verdade**: para o serviço, remove a notificação e remove o app
  dos recentes (`finishAndRemoveTask`).
- **Primeiro uso guiado**: onboarding animado, pedido de notificação explicado.
- **Sem anúncios**: nenhuma biblioteca de ads, analytics ou rastreamento. A
  internet é usada **apenas** para verificar atualizações no GitHub.
- **Layout responsivo**: tema escuro, dial animado, seletor com pílula que desliza,
  waveform reativa ao boost e cartões com profundidade. Funciona de 4" a tablet.
- **Ícone próprio** desenhado por código (`branding/make_icon.py`).

## Screenshots

| Dashboard | Notificação |
|:---:|:---:|
| <img src="docs/dashboard-final.png" width="240" /> | <img src="docs/notification.png" width="240" /> |

## Instalar

O APK pronto está em:

```
dist/SoundUP-1.0.1.apk
```

1. Copie o APK para o celular.
2. Permita "instalar apps de fontes desconhecidas" para o gerenciador de arquivos.
3. Instale e abra. Conclua o onboarding e permita as notificações.

Requisitos: Android 8.0 (API 26) ou superior.

## Como usar

- **Onboarding**: "Ativar SoundUP" liga o boost em 30% e inicia o serviço.
- **App aberto**: ajuste o nível no dial/seletor; o switch liga e desliga.
- **Notificação**: toque no toggle, em um dos percentuais ou no X. O app aberto
  reflete na hora. Tudo fica visível sem expandir nada.
- **Fechar**: toque no **X** da notificação. O boost para, a notificação some e o
  app sai dos recentes. O botão "Encerrar" do app faz o mesmo.

> Ao voltar pelo botão do Android, o app vai para segundo plano e continua ativo
> (é o comportamento esperado). Para encerrar, use o X.

## Atualizações

O SoundUP verifica a última release do GitHub **no máximo uma vez por dia** e
também pelo item **Atualizações** no dashboard. Se houver versão nova, mostra o
número e abre o APK/release no navegador. Não há download silencioso nem
instalação automática: o Android sempre pede confirmação.

A única chamada de rede do app é:

```
https://api.github.com/repos/NoShaar/SoundUP/releases/latest
```

O repositório já está configurado para `NoShaar/SoundUP` em
`UpdateChecker.REPO`. O workflow do GitHub Actions anexa o APK assinado à
release, então o botão "Baixar" aponta direto para o arquivo.

## Por que precisa de notificação?

O boost roda em um **foreground service** para continuar ativo com o app fechado.
O Android exige uma notificação persistente para esse tipo de serviço. No
Android 13+ é necessário conceder `POST_NOTIFICATIONS`; se negar, o boost
funciona, mas você perde o controle pela bandeja (o app mostra um aviso).

## Como o boost funciona

`BoostEngine` cria um `LoudnessEnhancer` na **sessão de saída global** (sessão 0)
e aplica o ganho em milibéis:

| Nível | Ganho no efeito |
|------:|------:|
| 0%    | 0 dB (desligado) |
| 15%   | +15 dB (1500 mB) |
| 30%   | +30 dB (3000 mB) |
| 50%   | +50 dB (5000 mB) |
| 80%   | +80 dB (8000 mB) |
| 100%  | +100 dB (10000 mB) |

O nível N% pede `N × 100 mB` ao `LoudnessEnhancer` (1% = 1 dB), a mesma escala do
MaxBoost. No Redmi Note 12 Pro (Android 15), `getTargetGain()` nativo retornou
**3000 mB = +30 dB** no nível 30%. A porcentagem é uma **escala de controle**, não
"30% mais alto": 30% = 31,6× a amplitude. O app mostra o dB real; use 15/30% no
dia a dia e evite 100% (o Android comprime os picos, mas distorce).

Além do `LoudnessEnhancer`, o app replica a cadeia do MaxBoost: `Equalizer` flat
na sessão 0, `DynamicsProcessing` padrão no Android 8–13 (API 28–33) e um tom
silencioso para acordar a saída quando não há música. O volume do sistema **não**
é alterado — use os botões do celular (o MaxBoost tem um slider separado).

Alguns fabricantes bloqueiam efeitos globais para apps de terceiros. Nesses
aparelhos o SoundUP mostra um aviso e mantém o áudio normal — sem crash. Não é
necessário root.

## Build

```bash
# Requisitos: JDK 17 e Android SDK 34
./gradlew assembleDebug        # APK de teste (sufixo .debug)
./gradlew assembleRelease      # APK assinado (se local.properties tiver a chave)
```

O projeto usa **zero dependências de runtime** (só o framework Android), por isso
o APK é pequeno e o build é rápido.

Para assinar o release, crie `signing/soundup-release.jks` e preencha
`local.properties`:

```properties
RELEASE_STORE_FILE=signing/soundup-release.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=soundup
RELEASE_KEY_PASSWORD=...
```

`signing/` e `local.properties` estão no `.gitignore`.

## Publicar no GitHub

1. Crie o repositório no GitHub, público e sem README.
2. No projeto:

```bash
git init -b main
git add .
git commit -m "SoundUP 1.0.0"
git remote add origin https://github.com/NoShaar/SoundUP.git
git push -u origin main
```

3. Em **Settings → Secrets and variables → Actions**, cadastre:

| Secret | Valor |
|---|---|
| `KEYSTORE_BASE64` | keystore em base64 (comando abaixo) |
| `KEYSTORE_PASSWORD` | senha do keystore |
| `KEY_ALIAS` | `soundup` |
| `KEY_PASSWORD` | senha da chave |

Windows:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("signing/soundup-release.jks"))
```

4. **Guarde o keystore.** Atualizações só instalam por cima da versão antiga se
   forem assinadas com a mesma chave. Se perder, o usuário precisa desinstalar.
5. Para soltar uma versão: suba `versionCode` e `versionName` em
   `app/build.gradle`, faça commit, crie a tag e envie:

```bash
git tag v1.0.1
git push origin v1.0.1
```

O workflow `.github/workflows/release.yml` compila, assina e anexa o APK à
release. O verificador do app compara a `versionName` com a tag e avisa quando
há algo novo. `dist/` é ignorado no git: o binário vive nas Releases.

## Estrutura

```
app/src/main/java/com/soundup/app/
├── MainActivity.java      onboarding + dashboard, permissões e animações
├── SoundUpService.java    foreground service + notificação RemoteViews
├── BoostEngine.java       LoudnessEnhancer na sessão global (ganho relativo)
├── ActionReceiver.java    ações da notificação (toggle e nível)
├── QuitActivity.java      X: encerra serviço, notificação e remove dos recentes
├── UpdateChecker.java     checagem da última release no GitHub
├── Prefs.java             fonte única de verdade (SharedPreferences)
├── Ui.java                edge-to-edge, insets e utilitários
└── ui/                    dial, switch, seletor, waveform, backdrop, max-width
```

## Privacidade

- **Sem anúncios**, sem analytics, sem crash reporting e sem SDKs de terceiros.
- `INTERNET` é usada apenas para consultar a última release no GitHub e abrir a
  página/APK de atualização. Nenhum dado pessoal é enviado.
- Estado salvo apenas em `SharedPreferences` local.

## Segurança auditiva

Ganhos altos podem distorcer o áudio e sobrecarregar alto-falantes. Comece em 30%
e aumente aos poucos. Evite uso prolongado no máximo, especialmente com fones.

## Licença

MIT — veja [LICENSE](LICENSE).
