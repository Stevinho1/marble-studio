# Marble Studio

Projeto Godot 4.7 para simulações e minigames de bolinhas.

Este repositório mantém o plugin Android nativo e a hospedagem de releases usada pelo atualizador. O pacote-fonte completo do jogo (cenas, scripts e bandeiras) é entregue separadamente como ZIP do projeto.

## Integração Android

- `android-plugin/`: implementação Java do plugin Godot Android v2.
- `addons/marble_android/`: integração de exportação do plugin no Godot.
- `.github/workflows/build-android-plugin.yml`: compila o AAR e o coloca no diretório do addon.

O plugin fornece captura de tela para gravação MP4, gravação sem áudio no primeiro corte, e abertura do instalador Android para um APK baixado pelo aplicativo.

## Atualizador

O app consulta a API de releases do repositório e procura o asset chamado exatamente `Marble-Studio.apk`. Para publicar uma atualização, crie uma release na interface do GitHub e anexe o APK com esse nome. Leia [GITHUB-RELEASES.md](GITHUB-RELEASES.md).

Todas as versões precisam manter o identificador `br.com.marblestudio.app`, a mesma chave de assinatura e um `version/code` maior. A instalação sempre é confirmada pelo Android.

## Estado

O código-fonte da integração e o workflow de compilação estão aqui. Isso não significa que o APK final já esteja compilado ou validado em um aparelho; a exportação e o teste precisam ser feitos no Godot Android Editor.
