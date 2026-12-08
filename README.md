# saquaTV — app IPTV para Android TV

App para Android TV / Google TV / TV box que carrega uma lista **M3U** e organiza o conteúdo em
**Ao Vivo**, **Filmes** e **Séries**. A interface é clara, com painéis de vidro ("liquid glass"),
e foi feita para o controle remoto.

## O que o app faz

- **Primeiro acesso:** cole o link M3U, abra um arquivo `.m3u` ou leia o **QR code** com o celular e
  cole o link por lá. O link aparece na TV na hora (servidor local na rede de casa, porta 8080).
- **Carrega uma vez e guarda:** a lista é baixada, separada e salva num cache no aparelho. Nas próximas
  vezes o app abre direto no Início. A lista só muda quando você escolhe **Ajustes › Atualizar agora**
  ou **Trocar lista**.
- **Separação automática:**
  - links no padrão Xtream (`/live/`, `/movie/`, `/series/`);
  - o atributo `tvg-type`;
  - a extensão do arquivo;
  - o nome do grupo;
  - nomes como `S01E02`, `1x02` ou `T1 E2`.
- **Séries:** episódios agrupados por série e temporada, com reprodução automática do próximo episódio.
- **Ao Vivo:**
  - categorias, busca por canal ou programa, filtros (HD/4K, Com guia, A–Z) e prévia do canal em foco;
  - guia de programação (EPG/XMLTV, detectado pela lista ou informado);
  - número do canal pelo controle.
- **Gerenciar canais:** janela para esconder categorias inteiras ou canais avulsos, com proteção
  opcional por **PIN** (útil para categorias adultas).
- **Filmes e Séries:** busca, filtros de ano, ordenação, categorias e favoritos.
- **Continuar assistindo:** retoma de onde parou.
- **Favoritos:** segure **OK** em qualquer canal, filme ou série.
- **Player** (Media3/ExoPlayer):
  - HLS, TS e MP4/MKV;
  - nova tentativa automática como HLS quando o formato não é reconhecido;
  - escolha de áudio e legenda e formato da tela (Ajustar / Preencher / Esticar).

## Controle remoto

| Onde | Tecla | Ação |
|---|---|---|
| Listas | OK | abrir / assistir |
| Listas | Segurar OK | favoritar |
| Listas | ◀ | abrir o menu lateral |
| Ao vivo | ▲▼ ou CH+/CH− | trocar de canal |
| Ao vivo | OK | lista de canais |
| Ao vivo | 0–9 | ir para o número do canal |
| Filmes/Séries | OK ou ⏯ | pausar / continuar |
| Filmes/Séries | ◀▶ | 10 s (segurando: 30 s, depois 60 s) |
| Filmes/Séries | ⏭ / CH+ | próximo episódio |
| Player | Menu ou Info | áudio, legendas e formato da tela |
| Qualquer tela | Voltar | voltar / sair |

## Compilar pelo GitHub (sem instalar nada)

O projeto já vem com o roteiro `.github/workflows/build.yml`. Ao enviar o código para um repositório
no GitHub, o próprio GitHub compila o app:

1. Crie um repositório (pode ser privado) e envie todos os arquivos desta pasta, **incluindo a pasta
   `.github`**.
2. Abra a aba **Actions**. O build "Build APK" começa sozinho e leva uns 5 a 8 minutos.
3. Quando ficar verde, clique nele e baixe **saquaTV-apk** em *Artifacts*. Dentro do arquivo está o
   `saquaTV.apk`.
4. Para ter um link fixo de download, crie uma tag (ex.: `v1.0.0`). O APK aparece em **Releases**.

## Como compilar e instalar no computador

1. Instale o **Android Studio** (versão Ladybug ou mais nova).
2. **File › Open** e escolha a pasta `SaquaTV`. Espere o Gradle sincronizar (baixa as dependências).
3. Para testar:
   - **Emulador:** crie um em *Device Manager* › *Television* › 1080p e clique em ▶ Run.
   - **TV real:** ative *Opções do desenvolvedor › Depuração USB/ADB* na TV e conecte com
     `adb connect IP_DA_TV`. A TV aparece no Android Studio para você rodar o app nela.
4. Para gerar o APK: **Build › Build App Bundle(s) / APK(s) › Build APK(s)**, ou no terminal:
   ```
   ./gradlew assembleRelease
   ```
   O APK fica em `app/build/outputs/apk/release/app-release.apk`. Instale com `adb install app-release.apk`
   ou mande para a TV por um app como *Send Files to TV* ou *Downloader*.

> O release usa a chave de debug para facilitar os testes. Antes de publicar na Play Store, crie a sua
> keystore em **Build › Generate Signed App Bundle / APK** e ajuste `signingConfig` em `app/build.gradle.kts`.

## Estrutura

```
app/src/main/java/com/saquatv/app/
├── SaquaApp.kt              cache de imagens (Coil)
├── MainActivity.kt
├── AppViewModel.kt          estado, carregamento, navegação, favoritos, ocultos, histórico
├── data/
│   ├── M3uParser.kt         leitura em fluxo + classificação ao vivo/filme/série
│   ├── LibraryBuilder.kt    agrupa categorias, séries/temporadas/episódios
│   ├── PlaylistCache.kt     cache binário (abre em < 1 s)
│   ├── PlaylistRepository.kt download com progresso (http, arquivo, gzip)
│   ├── EpgRepository.kt     guia XMLTV com cache de 12 h
│   ├── PhoneInputServer.kt  página para digitar o link pelo celular + QR code
│   └── UserPrefs.kt         preferências, PIN, retomar, continuar assistindo
├── player/                  player em tela cheia, prévia e fábrica de mídia
└── ui/                      tema (vidro, ícones), componentes com foco e telas
```

## Desempenho

- A lista é lida em fluxo, sem carregar o arquivo inteiro, e classificada uma única vez.
- Depois vem do cache binário.
- Listas com `LazyColumn`/`LazyVerticalGrid` usam chaves estáveis.
- Buscas e filtros rodam fora da thread principal, com espera curta entre teclas.
- Capas são carregadas no tamanho exibido, com cache em memória e em disco de 300 MB.
- A prévia do canal só abre o stream quando o foco para por ~0,8 s.
- No zapping, o player espera 0,3 s antes de trocar o stream.
- O efeito de vidro é simulado (sem desfoque em tempo real) para rodar liso em TV boxes simples.

Fonte Inter incluída sob a licença SIL Open Font License (veja `LICENSE-Inter-font.txt`).
