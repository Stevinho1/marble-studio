# Publicação de atualizações do Marble Studio

O aplicativo consulta a release mais recente em `https://api.github.com/repos/Stevinho1/marble-studio/releases/latest` e procura um asset chamado exatamente `Marble-Studio.apk`.

## Criar uma release
1. Exporte o APK assinado no Godot Android Editor.
2. No repositório, abra **Releases → Draft a new release**.
3. Crie uma tag superior à versão instalada, por exemplo `v0.8.1`.
4. Anexe o arquivo com o nome exato `Marble-Studio.apk`.
5. Publique a release.

## Regras
- Manter o identificador `br.com.marblestudio.app`.
- Manter a mesma chave de lançamento nas futuras versões.
- Aumentar `version/code` em cada release.
- Não publicar o arquivo JKS nem suas senhas.
- O Android sempre exige confirmação para instalar uma atualização.
