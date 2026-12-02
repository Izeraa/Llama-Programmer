# Llama Programmer

Aplicativo Android independente focado em executar/gerenciar llamafile e modelos locais. Esta distribuição inclui o módulo Gradle `:common-core` dentro do próprio repositório.

## Estrutura
- `:app` — interface Android e serviço de execução do Llama Programmer.
- `:common-core` — contratos de servidor llamafile e catálogo de modelos compartilháveis.

O app depende do módulo com `implementation(project(":common-core"))`. Não é necessário instalar outro APK.

## Grifo Agent
O Grifo Agent continua sendo um projeto independente no PC/Linux, escrito em Rust, com backend Rust e SQLite próprios. Ele não é incluído neste APK. Pode conectar-se ao servidor de inferência Android por HTTP e, quando necessário, por encaminhamento ADB.

## Build local
Requer JDK 17, Gradle 8.10.2 ou compatível e Android SDK 35. Execute `gradle :app:assembleDebug`.

O workflow `.github/workflows/build-apk.yml` instala as ferramentas e gera o APK no GitHub Actions.

> Observação: este ZIP não contém `gradlew`/Gradle Wrapper. O workflow do GitHub instala Gradle diretamente. Para build local, use Gradle instalado. Não foi possível compilar APK nesta preparação.
