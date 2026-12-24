# DriveX
App Android (Java, sem dependências) que lê a tela de oferta do Uber/99 Motorista e mostra um cartão
verde/amarelo/vermelho com R$/km, R$/hora, R$/min e lucro.
Build: GitHub Actions (.github/workflows/build.yml) gera o APK em Actions > Artifacts, ou `gradle assembleDebug`.
Teste da lógica: javac tools/ParserTest.java + OfferParser + Evaluator.
