# LearnUp para Galaxy A12

A beta 10 é uma edição de estudo offline. Inclui cinco módulos, exercícios comentados, simulações, planilha de prática, histórico de progresso, recuperação de dados locais e exportação do diagnóstico. O APK usa o mesmo identificador Android e a mesma assinatura das betas anteriores.

O APK assinado está nas Releases do GitHub. Baixe pelo navegador e abra em **Meus Arquivos → Downloads**. A instalação no Galaxy A12 aguarda confirmação. Esta edição recebe novas versões por instalação manual.

## Compilar

Use JDK 17 e o Android SDK 35 configurado via `ANDROID_HOME` ou `local.properties`.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Os testes locais executam os fluxos de estudo no Android 13 simulado (API 33). Para gerar o APK assinado e o manifesto da beta, configure `LEARNUP_KEYSTORE` e `LEARNUP_PASSWORD_FILE` com os arquivos de distribuição, mantidos fora do repositório.

```sh
tools/package_release.sh 0.1.0-beta.10-a12 12 ./pacote-beta.10-a12
```
