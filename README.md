# LearnUp

## Plataforma web

A plataforma web segue o [PRD Mestre do LearnUP](https://drive.google.com/file/d/1MDdBBYKSV_2GV7ERMN72Vjr-NqDGdRr9/view). O catálogo tem sete módulos, 21 aulas, 63 exercícios e sete laboratórios.

- **Python A01 a A03.** Primeiros passos, tipos, conversões, conferência de totais, recortes e limpeza de texto.
- **VBA B01 e B02.** Ambiente de macros, declarações, referências explícitas, datas, moeda e validação de entradas. O laboratório usa um .xlsx sem macros como base para uma cópia .xlsm. A execução real deve ser feita no Excel desktop autorizado.
- **SAP C01 e C02.** ERP, sessão, filtros, conciliação, layouts de exportação e triagem fiscal com arquivos CSV fictícios. A prática não abre conexão com SAP.

As questões usam avaliação estática no navegador. As análises guiadas apresentam dados tabulares, feedback por campo e uma resolução comentada. As aulas guiadas alternam conceitos, exemplos e um desafio por etapa. O aluno pode voltar, guardar um desafio respondido para revisão e retomar da etapa salva. A seção Material completo mantém o conteúdo e as referências disponíveis para consulta. A montagem de código por toque e as simulações linha a linha trabalham exemplos do curso. Nos exemplos de Python, **Experimentar no editor** abre o código da aula e permite voltar à mesma etapa.

O editor **Python no navegador** usa [Pyodide](https://github.com/pyodide/pyodide) em um Worker, separado da página, com carregamento sob demanda e saída limitada. O código roda no dispositivo. A primeira execução carrega uma versão fixada do interpretador pela CDN. Há execução livre, interrupção, limite de 8 segundos após iniciar o código e dois desafios avaliados com três casos cada. O arquivo .py baixado pelo editor pode ser executado com Python instalado no PC. Em um desafio, o arquivo inclui as entradas do primeiro caso.

O validador executa com Python local a solução de cada desafio e confere as saídas esperadas. Os exemplos VBA têm saídas esperadas revisadas no código e aguardam teste no Excel desktop.

Execute na raiz do repositório:

    python3 -m http.server 3000 --directory web
    python3 tools/validate_web.py
    node --test tools/validate_web_study.mjs

Abra http://localhost:3000/ no navegador. O validador confere IDs, pré-requisitos, questões e saídas de referência dos exemplos. O índice `web/data/curriculum.json` lista as trilhas e os módulos. Cada arquivo em `web/data/modules/` contém suas lições, exercícios e laboratório. `web/assets/js/` contém a interface e a persistência. `web/projects/` contém os arquivos iniciais para baixar.

O progresso e o tema são locais à origem e ao navegador. Em **Progresso**, exporte um JSON para trocar de dispositivo ou fazer backup. A importação oferece mesclar ou substituir após validar o arquivo. Downloads e referências são servidos com caminhos compatíveis com Pages.

O workflow [Publicar LearnUP no GitHub Pages](.github/workflows/pages.yml) valida o currículo e envia somente `web/`. No repositório **Hailton-Reis/LearnUP**, use **Settings → Pages → Build and deployment → GitHub Actions**. O plano da conta precisa oferecer Pages para repositórios privados. O repositório é público para usar o GitHub Pages gratuito. O workflow publica a partir da `main`, respeitando a regra de proteção do ambiente `github-pages`. O link publicado aparece em **Settings → Pages** e na execução do workflow.

### Referências de experiência no GitHub

- [freeCodeCamp · currículo](https://github.com/freeCodeCamp/freeCodeCamp/tree/main/curriculum). Aquecimento, aula, prática e revisão são partes editáveis do currículo. No LearnUP, o acesso às próximas atividades sai da tela Hoje e usa o mesmo índice de lições.
- [Exercism · trilha Python](https://github.com/exercism/python). Exercícios de conceito e prática têm finalidades distintas. Um [exercício com arquivo de teste](https://github.com/exercism/python/tree/main/exercises/practice/hello-world) exemplifica o contrato para futuros desafios de código livre.
- [Hedy · níveis e conteúdo](https://github.com/hedyorg/hedy/tree/main/content). O projeto separa os materiais por nível. A referência para o LearnUP é dosar a quantidade de conceitos por atividade e manter o conteúdo fora da interface.
- [Pyodide · Python no navegador](https://github.com/pyodide/pyodide). O LearnUP usa o interpretador no site estático sob demanda e combina a execução local com casos de teste próprios.
- [ts-fsrs · agendamento](https://github.com/open-spaced-repetition/ts-fsrs). Referência para avaliar quando houver histórico suficiente para revisão espaçada. A prática rápida atual usa a fila de erros e completa a sessão com questões da trilha escolhida.

O conteúdo, a apresentação e os exercícios do LearnUP são próprios. A tela Hoje oferece um atalho para a aula em foco e para uma sessão de até três questões. Se a sessão for interrompida, ela continua na mesma aba; as tentativas já verificadas ficam no progresso do navegador.

## Aplicativo Android anterior

Aplicativo Android de estudo pessoal, com uma trilha inicial de automação de rotinas de trabalho. Inclui cinco módulos que vão de fórmulas do Excel a relatórios SAP e dados de API para Power BI.

## Compilar

Requisitos locais: JDK 17 ou 21, SDK Android 35 e Android Build Tools. Em uma máquina com Android Studio, configure o SDK no IDE ou indique o caminho em `local.properties` / `ANDROID_HOME`.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```

O APK de desenvolvimento fica em `app/build/outputs/apk/debug/app-debug.apk`. Ele usa assinatura de desenvolvimento. Os testes locais cobrem navegação até um exercício, persistência, deduplicação de tentativas e exportação de diagnóstico. O aplicativo usa Java e Kotlin, com interfaces Android tradicionais e Jetpack Compose. O Android mínimo é o 8.0 (API 26).

## Edição de estudo

A edição inicial inclui a trilha de automação, simulações, histórico local, diagnóstico e o canal de atualizações por GitHub. Ela funciona para estudar sem conta. As integrações com Drive e Gemini ficam ocultas nesta edição.

### Beta 2

O módulo SAP com Excel inclui uma simulação de dois relatórios sobrepostos. Você pode importar cada extração fictícia, comparar os totais com a origem e reconciliar os pedidos pela chave.

Em Progresso, a última tentativa de cada módulo orienta a revisão. O histórico abre os acertos e erros por pergunta. As novas tentativas preservam a versão das perguntas respondidas. As tentativas da beta anterior continuam no mesmo arquivo local e podem mostrar detalhes quando as perguntas correspondem ao registro.

## Conectar ao Google em builds de desenvolvimento

Habilite as telas com `-PlearnupGoogleEnabled=true`. A interface inicia o consentimento oficial do Google Play services. Para uma distribuição, cadastrar no Google Cloud o cliente OAuth Android correspondente a `br.com.learnup.app` e à impressão digital SHA-1 da chave que assina o APK. Habilitar a Drive API, configurar o consentimento e adicionar as contas de teste quando exigido.

- **Drive.** Escolher Sincronizar com Google Drive em Ajustes. A pasta de dados do aplicativo recebe os módulos pessoais, posições de leitura e tentativas. O fluxo desta versão é manual. A primeira autorização vincula a biblioteca local à conta escolhida.
- **Gemini.** Informar o ID de um projeto do usuário com acesso à Generative Language API e um modelo disponível na conta. A autorização e a concessão de quota dependem da configuração do Google. A geração usa o assunto digitado, valida o JSON e solicita uma segunda avaliação de conteúdo antes de disponibilizar o módulo. Os exercícios gerados são questões comentadas. Checagem de fontes, testes executáveis de código e ingestão de documentos ainda fazem parte do escopo da beta.

O APK não embute credenciais de usuário ou chaves de API. Este recorte requer validação em aparelho com Google Play services e um projeto OAuth configurado antes de considerar as duas integrações prontas.

## Atualizações do aplicativo

A origem padrão é `Hailton-Reis/LearnUP`. Para configurar outro repositório durante o build, use `-PlearnupReleaseRepo=OWNER/REPO`. Use explicitamente uma origem vazia para desativar a consulta. O app usa um manifesto JSON em cada release e confere compatibilidade, tamanho, SHA-256, identificação do aplicativo e assinatura antes de oferecer a instalação. Publique APKs assinados com a mesma chave usada na versão anterior. O atualizador consulta releases públicas, sem autenticação. Enquanto o repositório for privado, baixe os APKs pela página de Releases após entrar no GitHub.

Formato do manifesto, com campos preenchidos a partir do APK publicado:

```json
{
  "applicationId": "br.com.learnup.app",
  "version": "0.1.0-beta.1",
  "versionCode": 2,
  "minSdk": 26,
  "apk": "LearnUp-0.1.0-beta.1.apk",
  "size": 0,
  "sha256": "substituir-pelo-sha256-em-hex-do-apk"
}
```

A tag deve ter a mesma versão do manifesto com o prefixo `v`. Configure número e nome com `-PlearnupVersionCode=2 -PlearnupVersionName=0.1.0-beta.1`. Gere o manifesto a partir do APK já assinado com:

```sh
python3 tools/release_manifest.py LearnUp-0.1.0-beta.1.apk --aapt "$ANDROID_HOME/build-tools/35.0.0/aapt" > manifest.json
```

Faça um teste de atualização instalando o candidato anterior e completando uma atividade antes de aplicar a versão final.

## Diagnóstico

Ajustes → Exportar relatório técnico gera um ZIP local contendo manifesto e histórico limitado de eventos do aplicativo. O usuário escolhe o destino pelo menu de compartilhamento do Android. O pacote inclui metadados técnicos e eventos com campos restritos, sem material de estudo, chaves ou conteúdo de requisições. Se o arquivo local não puder ser carregado, o app preserva o arquivo de origem e abre o diagnóstico em modo de recuperação. Quando há uma cópia anterior, o usuário pode restaurá-la após a validação, guardando o original danificado.

## Distribuição local antes do GitHub

O usuário pode instalar o APK assinado diretamente e estudar usando a biblioteca incluída. A consulta de atualizações pode informar que o canal ainda está indisponível até o repositório e a primeira Release existirem. Isso não interfere na leitura, nos exercícios ou no histórico local.

Para empacotar a próxima versão em Linux, configure `ANDROID_HOME`, `LEARNUP_KEYSTORE` e `LEARNUP_PASSWORD_FILE` no ambiente. Use a chave de distribuição existente e mantenha o keystore e a senha fora do código. O alias padrão é `learnup`. A ferramenta compila, executa os testes, verifica a assinatura e gera o APK com seu manifesto em um diretório novo. Ela não envia arquivos ao GitHub.

```sh
tools/package_release.sh 0.1.0-beta.2 3 ./pacote-beta.2
```

O código da versão deve crescer a cada release. Para instalar sobre a beta anterior, preserve o identificador `br.com.learnup.app` e a chave de assinatura. O caminho manual funciona antes da publicação. Ao colocar os mesmos arquivos numa GitHub Release pública, a consulta no app passa a descobrir versões compatíveis pelo canal configurado. A primeira instalação sobre uma beta anterior deve ser testada em aparelho com um exercício já concluído para conferir a preservação do progresso.

## Beta 3 · Identidade visual

O ícone adaptativo e a marca do cabeçalho usam uma imagem PNG original, empacotada em `app/src/main/res/drawable-nodpi/learnup_brand.png`. A interface usa **DM Sans** nos controles e no texto corrido e **Instrument Serif** nos títulos. As duas fontes ficam incluídas no APK para uso offline, com as respectivas licenças OFL em `app/src/main/assets/fonts`.

A tela inicial mostra quantos módulos já tiveram uma tentativa, a leitura e o quiz indicam em que etapa o usuário está e os cartões de trilha recebem pictogramas por tipo de conteúdo. As transições e os indicadores animados seguem a configuração de animações do sistema. O armazenamento do progresso continua no mesmo formato utilizado pela beta.2.

### Beta 4 · Monograma

A marca passa a usar um “L” em fita dobrada com três planos verdes. O PNG original aparece no cabeçalho e no centro do ícone adaptativo. A margem do ícone protege as pontas do monograma no recorte do Android. O conteúdo de estudo e o formato do progresso permanecem os mesmos da beta.3.


### Beta 5 · Prática no Excel

Os módulos Fórmulas do Excel, SAP com Excel e API para Power BI oferecem a ação **Praticar no Excel**. Cada exercício tem instruções e um resultado esperado que o estudante pode revelar depois de resolver. A ação de salvar usa o seletor de arquivos do Android. O XLSX fica no APK, funciona offline e inclui dados fictícios, três abas e uma tabela pronta para importar no Power Query.

### Beta 6 · Kotlin e Jetpack Compose

A tela **Praticar no Excel** usa Kotlin e componentes Material 3 do Jetpack Compose. A tela nativa em Java abre a nova atividade no módulo escolhido, e ambos os fluxos usam o mesmo catálogo e a mesma planilha offline. O salvamento usa o seletor nativo de documentos através da Activity Result API. O gabarito começa oculto e permanece aberto ao girar a tela se já tiver sido revelado.

A migração é por tela. Os outros módulos e os dados locais continuam a usar a implementação existente. O identificador Android, a chave de assinatura e o formato de armazenamento de progresso são mantidos nas novas versões.

### Beta 7 · Progresso em Compose

A tela **Progresso** mostra os módulos praticados, a fila de revisão e o histórico de todas as tentativas. Um módulo aparece em **Para revisar** quando a tentativa mais recente inclui erros e sai da fila quando a tentativa seguinte é concluída sem erros. O histórico preserva os resultados anteriores.

Ao abrir uma tentativa, é possível alternar entre todas as respostas e apenas os erros, voltar à lista ou retomar o módulo. A tela lê os mesmos dados locais das versões anteriores e funciona offline. Nenhum formato novo de armazenamento é necessário.

### Pacote de diagnóstico para Galaxy A12

As betas 6 e 7 usam o empacotamento padrão do Gradle para bibliotecas nativas. Para testar a extração pelo instalador em um aparelho que fica em “Instalando…”, gere uma versão com `LEARNUP_EXTRACT_NATIVE_LIBS=true` na execução de `tools/package_release.sh`. O identificador, a chave e os dados do app continuam os mesmos. Use um código de versão maior para testar sobre uma instalação existente. O resultado deve ser confirmado no aparelho que apresentou o problema.

### Edição de recuperação para Galaxy A12

Use `LEARNUP_CLASSIC_UI=true` ao executar o empacotador para selecionar as telas Android em Java. Esse APK usa o mesmo identificador, assinatura, catálogo offline, planilha e formato de progresso. A interface Compose fica disponível na configuração padrão do projeto. A variante de recuperação serve para testar a instalação sem as dependências do Compose em aparelhos que travaram na beta.6 ou posterior.

### Beta 10 · Estudo offline no Galaxy A12

O código da edição de estudo para o Galaxy A12 está na branch `beta/a12-offline`. A versão `0.1.0-beta.10-a12` mantém o catálogo, os exercícios, a planilha, o histórico e o diagnóstico. O APK usa apenas componentes do Android e requer download manual. A instalação no Galaxy A12 aguarda confirmação.
