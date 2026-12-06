# Tasks — Motor de Cálculo de Reembolso

**Base:** `spec.md` 2.0 (Aprovada) · `plan.md` 1.4 · `DECISIONS.md` (D-001 a D-006) · **Criado em:** 2026-12-04 · **Fase 6 (Desafio 2) criada em:** 2026-12-06 (T-001 a T-030 foram feitas sobre a spec 1.4 e continuam válidas: sem arquivos de política e de câmbio o comportamento é o da 1.4)

> Cada task é pequena o bastante para virar **um commit**. Se você não consegue
> descrever o critério de aceite como "o teste X passa", a task está grande demais.
>
> Marque `[x]` conforme conclui — ao longo do caminho, não tudo no fim. O histórico
> de quando cada task foi marcada é lido na correção.

**Formato do commit:** `feat(T-003): <descrição>` · `test(T-003): <descrição>`. Quando o teste
for escrito antes do código, pode haver dois commits da mesma task (`test(T-0NN)` e depois
`feat(T-0NN)`); registre os dois hashes no campo **Commit**. Mudanças só de documentação:
`docs(spec):`, `docs(plan):`, `docs(tasks):`.

**Campos de cada task:** *Objetivo* (o que entrega) · *Atende* (RN, AMB e decisões da spec) ·
*Depende de* · *Concluída quando* (critério de aceite: o teste que passa) · *Verificar*
(comando; verificados com o `pom.xml` desde a T-001 e conferidos na T-030) · *Commit*.

**Convenções válidas para todas as tasks** (não repetidas em cada uma):
- Nenhuma task cria regra de negócio: o que vale é a spec vigente (2.0; as T-001 a T-030 foram feitas sobre a 1.4). Se o código pedir algo que a spec
  não diz, parar e avisar (é bug de spec; corrigir a spec primeiro e registrar no `DECISIONS.md`).
- Todo teste de regra leva `@Tag("RN-0NN")` (e `@Tag("AMB-0NN")` quando cobre ambiguidade) e nome
  que começa pelo ID da regra (`rn005_d004_...`), conforme `plan.md`, seção 6.
- Valores monetários são `BigDecimal` escala 2, `HALF_UP`, `compareTo`; nunca `double`.
- O resultado esperado do exemplo oficial é escrito **à mão** a partir da tabela 7.1 da spec.
- Pacote base `reembolso`; núcleo sem dependência de Jackson, arquivo ou CLI (DT-002).
- A task só é marcada `[x]` com os testes dela passando **e** os das tasks anteriores.
- Nada de Spring Boot, banco de dados, interface gráfica, injeção de dependências ou biblioteca de
  log. (Na Fase 6, o arquivo de política e o de câmbio do envelope deixam de ser proibidos, D-005 e
  D-006; as T-001 a T-030 foram feitas com a proibição em vigor.)

**Antes da T-001 (pré-requisito de processo, não é task de código):** `spec.md`, `plan.md`,
`DECISIONS.md` e `CLAUDE.md` estão modificados e sem commit. Commitá-los antes de iniciar o
código, em commits separados `docs(spec): ...`, `docs(plan): ...`, `docs(tasks): ...`, para o
histórico mostrar a ordem spec → plan → tasks → código. `debug.log` não deve entrar em commit.

---

## Fase 1 — Fundação

- [x] **T-001** — Criar o `pom.xml` e o esqueleto do build
  - **Objetivo:** projeto Maven com Java 21, Jackson (`jackson-databind`), JUnit 5 e
    `maven-shade-plugin` (jar `motor-reembolso.jar`, classe `main` no manifesto); **verificar a
    compatibilidade e fixar as versões** (versões estáveis compatíveis com Java 21, conferidas em
    uso real, não de memória). Confirmar na versão fixada os nomes exatos das opções do Jackson
    para chave repetida estrita, números como `BigDecimal` e `WRITE_BIGDECIMAL_AS_PLAIN`
    (DT-003) e registrá-los em comentário no `pom.xml`/classe de configuração do leitor. Incluir
    uma classe `main` mínima que ainda não calcula nada e **um único teste de fumaça** (sem regra
    de negócio) só para provar que o JUnit roda.
  - **Atende:** plan seções 1 e 7 (build, risco "build/jar falhar"); nenhuma RN.
  - **Depende de:** nada.
  - **Concluída quando:** `mvn test` roda o teste de fumaça e passa; `mvn package` gera
    `target/motor-reembolso.jar`; `java -jar target/motor-reembolso.jar` executa sem erro de
    carga de classe.
  - **Verificar:** `mvn test` · `mvn package` · `java -jar target/motor-reembolso.jar`
  - **Commit:** `303914b`

- [x] **T-002** — Objeto `Politica` (60 / 80 / 250, fator 1,50, limiar 100,00)
  - **Objetivo:** objeto imutável com os parâmetros da seção 4 do plano e o cálculo do limite
    efetivo (base × fator de viagem; × diárias em hospedagem), injetável.
  - **Atende:** RN-001, RN-002, RN-003, RN-005, RN-006 (só os valores); DT-005.
  - **Depende de:** T-001.
  - **Concluída quando:** `PoliticaTest` passa: 60,00; 80,00; 250,00; fator 1,50 resultando em
    90,00, 120,00 e 375,00; limiar 100,00 com comparação estritamente maior.
  - **Verificar:** `mvn test -Dtest=PoliticaTest`
  - **Commit:** `957ff61`

- [x] **T-003** — Tipos do modelo (entrada bruta, saída e erro de entrada)
  - **Objetivo:** tipos imutáveis da seção 3 do plano: `Bruto` (Ausente, Nulo, Texto,
    Numero com `escritoComoInteiro`, Booleano, Outro), `EntradaBruta`, `DespesaBruta`, `Codigo`,
    `Motivo`, `Status`, `Aviso`, `Totais`, `ResultadoDespesa`, `ResultadoGeral` e `ErroDeEntrada`.
    Só estrutura de dados; nenhuma regra.
  - **Atende:** plan seção 3; RN-013 (estrutura do resultado); AMB-019 (um `Motivo` por despesa).
  - **Depende de:** T-001.
  - **Concluída quando:** `ModeloTest` passa: `Codigo` tem exatamente os códigos da seção 4.2 da
    spec e mais `COMPETENCIA_INCONSISTENTE` para aviso; `ResultadoDespesa` aceita nulo em
    `valorOriginal`, `limiteAplicado` e `emViagem` e rejeita nulo em `valorAprovado` e
    `valorRecusado`; os tipos são imutáveis.
  - **Verificar:** `mvn test -Dtest=ModeloTest`
  - **Commit:** `1b6dcb8`

- [x] **T-004** — Arredondamento monetário (RN-011)
  - **Objetivo:** função única que converte um `BigDecimal` lido para escala 2, `HALF_UP`
    (negativos: empate se afasta do zero), usada por todo o núcleo.
  - **Atende:** RN-011, AMB-014, PD-6.
  - **Depende de:** T-001.
  - **Concluída quando:** `Rn011ArredondamentoTest` passa: 33,333 → 33,33; 33,335 → 33,34;
    33,3349 → 33,33; 0,005 → 0,01; 0,004 → 0,00; 100,004 → 100,00; 100,005 → 100,01;
    −0,005 → −0,01; −45,005 → −45,01; −0,004 → 0,00; resultados sempre em escala 2 e comparados
    com `compareTo`.
  - **Verificar:** `mvn test -Dtest=Rn011ArredondamentoTest`
  - **Commit:** `5ef6d59`

## Fase 2 — Leitor de entrada

- [x] **T-005** — Leitor: JSON legível para valores brutos
  - **Objetivo:** ler o arquivo em UTF-8 e produzir `EntradaBruta`, classificando cada campo em
    `Ausente`, `Nulo`, `Texto`, `Numero` (`BigDecimal` + `escritoComoInteiro`), `Booleano` ou
    `Outro`. Não decide validade. `colaborador.nome` e `colaborador.centro_custo` não são lidos.
    JSON ilegível (malformado, texto depois do JSON) → `ErroDeEntrada`.
  - **Atende:** RN-012 (arquivo ilegível), AMB-021 (distinção ausente × `null`), PD-2, PD-3
    (classificação de inteiro), confirmação 2 da D-002; DT-002, DT-003.
  - **Depende de:** T-001, T-003.
  - **Concluída quando:** `LeitorDeEntradaTest` passa: `Ausente` ≠ `Nulo`; `2` com
    `escritoComoInteiro` verdadeiro; `2.0`, `2e0` e `1E2` com falso; `"2"` como `Texto`; objeto e
    lista como `Outro`; JSON malformado e texto depois do JSON → `ErroDeEntrada`; acentos
    preservados; `colaborador.nome` e `centro_custo` de qualquer tipo sem efeito; o exemplo
    oficial é lido sem erro.
  - **Verificar:** `mvn test -Dtest=LeitorDeEntradaTest`
  - **Commit:** `d2a3012`

- [x] **T-006** — Leitor: chave repetida e números sem perda
  - **Objetivo:** ligar a detecção estrita de chave repetida (em qualquer objeto) e garantir
    que números decimais nunca passem por `double`; número grande demais para os limites do
    Jackson vira entrada ilegível.
  - **Atende:** RN-012 (chave repetida), AMB-018, PD-4; RN-011 (leitura exata); DT-003, DT-011-A.
  - **Depende de:** T-005, T-004.
  - **Concluída quando:** `LeitorDeEntradaTest` (casos novos) passa: chave repetida na raiz, em
    `colaborador`, em `periodo` e numa despesa (mesmo com valores iguais) → `ErroDeEntrada`;
    `33.335` e `100.005` lidos do JSON e arredondados dão 33,34 e 100,01 (prova de que não houve
    `double`); `0.1` mantém o valor exato.
  - **Verificar:** `mvn test -Dtest=LeitorDeEntradaTest`
  - **Commit:** `aac4437`
  - **Ajuste posterior (D-003, 2026-12-05):** a frase do Objetivo "número grande demais para os
    limites do Jackson vira entrada ilegível" foi substituída pela D-003 (spec 1.3, AMB-022): um
    número bem formado grande classifica só a despesa. O ajuste do leitor (leitura por tokens,
    DT-012) é feito e testado na **T-011**. Esta task continua `[x]` com o mesmo commit; nada
    nela é reaberta.

## Fase 3 — Núcleo de regras

### Validação do arquivo e passagem A (elegibilidade)

- [x] **T-007** — Validação do arquivo e lista de despesas vazia
  - **Objetivo:** o núcleo valida a estrutura antes de qualquer passo: `colaborador` objeto,
    `colaborador.id` texto, `periodo` objeto com `competencia` (texto `AAAA-MM`, mês 01–12),
    `inicio` e `fim` datas válidas, `inicio` ≤ `fim`, `despesas` lista. Falha → `ErroDeEntrada`
    legível, sem resultado. Lista vazia é válida e gera `ResultadoGeral` vazio com contagens 0 e
    totais 0,00. Cria o ponto de entrada do núcleo (`Processador`) e a verificação de que o
    arquivo inválido nunca chega ao passo 1.
  - **Atende:** RN-012 (arquivo, período válido, lista vazia), RN-013 (totais zerados),
    AMB-018, PD-5, PD-7, confirmação 3 da D-002, complemento da D-002 (estrutura de entrada).
  - **Depende de:** T-003, T-005.
  - **Concluída quando:** `Rn012ValidacaoDaEntradaTest` (parte arquivo) passa: `colaborador.id`
    ausente, `null` e numérico (`417`) → erro; `colaborador` e `periodo` ausentes, `null`, texto
    ou lista → erro; `competencia` ausente, `null`, número, `2026-7`, `2026-13`, `2026-00`,
    `julho de 2026` → erro; `inicio`/`fim` inválidos (`2026-02-30`) → erro; `inicio` posterior a
    `fim` → erro; `inicio` igual a `fim` → válido; `despesas` ausente, `null` ou não lista →
    erro; `despesas: []` → `resultados` vazia, quatro contagens 0, `total_aprovado`,
    `total_recusado` e `total_estornos_ignorados` 0,00.
  - **Verificar:** `mvn test -Dtest=Rn012ValidacaoDaEntradaTest`
  - **Commit:** `a4094bc`

- [x] **T-008** — Aviso de competência inconsistente
  - **Objetivo:** gerar o aviso `COMPETENCIA_INCONSISTENTE` quando `inicio` ou `fim` estão fora
    do mês de `competencia`; o cálculo segue usando `inicio`/`fim`. Sem aviso quando o período
    está dentro do mês (inclusive parcial).
  - **Atende:** RN-007 (aviso), AMB-010, PD-5 (competência válida mas divergente).
  - **Depende de:** T-007.
  - **Concluída quando:** `Rn007CompetenciaTest` (parte aviso) passa: competência 2026-07 com
    `fim` 2026-08-05 → aviso e cálculo segue; período 10/07 a 20/07 → sem aviso; exemplo oficial
    → nenhum aviso.
  - **Verificar:** `mvn test -Dtest=Rn007CompetenciaTest`
  - **Commit:** `7b2e22b`

- [x] **T-009** — Passo 1a: campos e tipos da despesa
  - **Objetivo:** primeira etapa da lista ordenada da passagem A (declarada em um só lugar,
    DT-001). Obrigatórios (`id`, `data`, `categoria`, `valor`, `tem_nota_fiscal`) ausentes ou
    `null`, tipos errados, `data` inválida → `DADOS_INVALIDOS`. Opcionais: ausente usa padrão
    (`descricao`/`fornecedor` vazios, `em_viagem` falso, `quantidade_diarias` 1); presente com
    tipo errado ou `null` invalida. `quantidade_diarias` só é lida e validada em hospedagem
    (categoria normalizada com `Locale.ROOT`, só para esse fim); nas demais, ignorada inclusive
    `null` e `2.0`. Item de `despesas` que não é objeto → despesa inválida. Despesa inválida não
    lança exceção.
  - **Atende:** RN-012, RN-003 (validação de `quantidade_diarias`), AMB-004, AMB-021, PD-2,
    PD-3, confirmações 1 e 2 da D-002.
  - **Depende de:** T-007.
  - **Concluída quando:** `Rn012ValidacaoDaEntradaTest` (parte despesa) e
    `Rn003HospedagemPorDiariaTest` (parte validação) passam: `descricao`, `fornecedor` e
    `em_viagem` ausentes → padrão e calculada; `null`/número/`"true"` → `DADOS_INVALIDOS`;
    `quantidade_diarias` 0, negativa, `1.5`, `2.0`, `2e0`, `"2"`, `true`, `null` em hospedagem →
    `DADOS_INVALIDOS`; `2` vale; `5`, `2.0` e `null` em alimentação ignorados; item de lista que
    é número ou texto → `DADOS_INVALIDOS` mantendo sua posição.
  - **Verificar:** `mvn test -Dtest=Rn012ValidacaoDaEntradaTest,Rn003HospedagemPorDiariaTest`
  - **Commit:** `b1a2560`

- [x] **T-010** — Passo 1b: `id` repetido
  - **Objetivo:** registro de `id` já vistos; a primeira ocorrência reserva o `id` mesmo se for
    recusada por outro motivo; ocorrências seguintes → `DADOS_INVALIDOS`, descrição cita a posição
    da primeira, qualquer que seja o conteúdo, e não consomem saldo.
  - **Atende:** RN-012, AMB-018, D-001 (confirmações 2 e 3; pendência do `d-008` repetido).
  - **Depende de:** T-009.
  - **Concluída quando:** `Rn012ValidacaoDaEntradaTest` (parte `id`) comprova o contrato do
    `RegistroDeIds`, isolado das demais etapas: os `id` são registrados na ordem de entrada; duas
    despesas com `d-006`, segunda diferente → a segunda é recusada com `DADOS_INVALIDOS` e a
    descrição cita a posição da primeira (a primeira segue para as etapas seguintes); segunda
    idêntica → `DADOS_INVALIDOS` e não `DUPLICATA`; três ocorrências → segunda e terceira
    recusadas; a primeira ocorrência reserva o `id` mesmo que seja recusada por outro motivo
    (caso `d-008`, no nível do registro); `id` ausente ou que não é texto não reserva nada.
    Os critérios de integração ficam nas tasks que os comprovam: `FORA_DA_COMPETENCIA` na
    primeira de `d-008` e uso do registro na ordem da passagem A → T-017; `id` repetido não consome
    saldo → T-020 e T-021; uma entrada de saída por ocorrência, em ordem, e aprovado 0,00 da
    segunda `d-008` → T-022.
  - **Verificar:** `mvn test -Dtest=Rn012ValidacaoDaEntradaTest`
  - **Commit:** `8f7da37`

- [x] **T-011** — Passo 1c: valor ilegível e valor zero
  - **Objetivo:** `valor` ausente, `null` ou não numérico → `DADOS_INVALIDOS` com `valor_original`
    nulo, aprovado e recusado 0,00, sem contribuir com valor para os totais (conta em
    `recusadas`). `valor` que vale zero depois de arredondado (usa T-004) → `DADOS_INVALIDOS`
    com `valor_original` 0,00. Despesa inválida com valor positivo legível: aprovado 0,00 e
    recusado igual ao original. **D-003 (AMB-022):** número bem formado de tamanho extremo no
    `valor` (coeficiente > 1.000 dígitos, expoente fora de −1.000 a +1.000, parte inteira
    > 1.000 dígitos) é valor não lido: `DADOS_INVALIDOS`, `valor_original` nulo, antes de qualquer
    arredondamento. Para isso esta task **ajusta o leitor** (DT-012): leitura por tokens, número
    classificado pelo texto como `Numero` ou `NumeroExtremo`; atualiza os testes da T-005/T-006
    que afirmavam "número com mais de 1.000 caracteres é erro de arquivo".
  - **Atende:** RN-012, RN-011, AMB-020, AMB-022, PD-1, confirmação 4 da D-002, D-003; DT-012.
  - **Depende de:** T-004, T-009.
  - **Concluída quando:** `Rn012ValidacaoDaEntradaTest` (parte valor), `Rn011ArredondamentoTest`
    (parte zero) e `LeitorDeEntradaTest` (tamanho dos números) passam: `valor` ausente, `null`,
    `"72.50"` e de tamanho extremo → despesa inválida com `valor_original` nulo, aprovado 0,00 e
    recusado 0,00; valor 0,00, 0,004 e −0,004 → `DADOS_INVALIDOS` com `valor_original` 0,00;
    despesa inválida com valor legível e positivo → aprovado 0,00 e recusado igual ao original;
    leitor: `1E999999999`, `-1E999999999`, `1E-999999999` e `1E-2147483648` → `NumeroExtremo`;
    nos limites (1.000 dígitos, `1E999`, `0.001E1000`, expoente ±1000) → `Numero`; além deles
    (1.001 dígitos, `1E1000`, `1E1001`, `1E-1001`) → `NumeroExtremo`; `1E-1000` → `Numero` e valor
    0,00 depois de arredondado; número mal formado (`1E`, `1.`, `.5`, `01`, `+1`) segue sendo
    erro de arquivo; arquivo com uma despesa de tamanho extremo e outra válida: as duas são
    classificadas e validadas, sem exceção; número de milhões de dígitos classificado em tempo
    curto. **Movido para a T-022** (depende de limite, saldo e totais, ainda inexistentes): essa
    despesa + `d-006` → `total_aprovado` 54,90, `total_recusado` 0,00, `aprovadas_integralmente` 1,
    `recusadas` 1.
  - **Verificar:** `mvn test -Dtest=Rn012ValidacaoDaEntradaTest,Rn011ArredondamentoTest,LeitorDeEntradaTest`
  - **Commit:** `66e1b22`

- [x] **T-012** — Passo 1d: estorno
  - **Objetivo:** valor negativo depois de arredondado → `VALOR_NEGATIVO`, aprovado 0,00,
    recusado 0,00, somado em `total_estornos_ignorados`; não abate saldo nem outras despesas.
  - **Atende:** RN-010, RN-011, AMB-013, AMB-014, PD-6; D-003 (valor de tamanho extremo, mesmo
    negativo, não é estorno).
  - **Depende de:** T-004, T-009.
  - **Concluída quando:** `Rn010EstornosTest` passa, no nível da etapa (que devolve o motivo e o
    valor do estorno para o total): `d-009` → `VALOR_NEGATIVO`, aprovado 0,00, recusado 0,00,
    estorno de −45,00; −0,005 → `VALOR_NEGATIVO` com estorno de −0,01; −45,005 → −45,01;
    despesa inválida com valor zero, valor não lido e `valor` de tamanho extremo negativo
    (`-1E999999999`) não são estorno e não informam valor de estorno; a etapa não cria nem
    consome saldo. **Movido para as tasks que o comprovam:** soma em `total_estornos_ignorados`
    (−45,00 e −0,01) → T-022; despesa de 50,00 de transporte no mesmo dia do estorno recebe 50,00
    → T-021 (que já a cita).
  - **Verificar:** `mvn test -Dtest=Rn010EstornosTest`
  - **Commit:** `ec1ac30`

- [x] **T-013** — Passo 2a: competência da despesa
  - **Objetivo:** recusar com `FORA_DA_COMPETENCIA` a despesa cuja `data` está fora de
    `inicio`–`fim` (inclusive nas pontas), antes de avaliar a categoria.
  - **Atende:** RN-007, AMB-010.
  - **Depende de:** T-009.
  - **Concluída quando:** `Rn007CompetenciaTest` (parte data) passa: `d-008` (15/04) recusada;
    30/06 recusada; 01/07 e 31/07 aceitas; 01/08 recusada; `inicio` igual a `fim` aceita só o
    dia; despesa fora do período e de categoria desconhecida → motivo `FORA_DA_COMPETENCIA`.
  - **Verificar:** `mvn test -Dtest=Rn007CompetenciaTest`
  - **Commit:** `2a6dbf6`

- [x] **T-014** — Passo 2b: categorias
  - **Objetivo:** normalizar a categoria por caixa e aceitar só `alimentacao`,
    `transporte_urbano`, `hospedagem`; as demais → `CATEGORIA_NAO_REEMBOLSAVEL`.
  - **Atende:** RN-009, AMB-012.
  - **Depende de:** T-013.
  - **Concluída quando:** `Rn009CategoriasTest` passa: `d-005` (`coworking`) recusada;
    `d-014` (`ALIMENTACAO`) aceita como alimentação; `Alimentacao` aceita; `alimentação` e
    `alimentacao ` (espaço) recusadas.
  - **Verificar:** `mvn test -Dtest=Rn009CategoriasTest`
  - **Commit:** `bc72d0f`

- [x] **T-015** — Passo 3: nota fiscal
  - **Objetivo:** exigir nota quando o valor original arredondado é estritamente maior que
    100,00; sem nota → `NOTA_FISCAL_AUSENTE`, recusa integral (nenhum valor parcial). Avaliada
    sobre o valor arredondado e antes de duplicata e de limite.
  - **Atende:** RN-005, AMB-005, AMB-006.
  - **Depende de:** T-002, T-014.
  - **Concluída quando:** `Rn005NotaFiscalTest` passa: `d-003` (100,00 sem nota) segue;
    `d-004` (100,01 sem nota) recusada; `d-013` (690,00 sem nota) recusada integralmente;
    `d-010` com nota segue; 100,004 sem nota segue; 100,005 sem nota recusada; 110,00 sem nota
    em viagem recusada (limiar não muda).
  - **Verificar:** `mvn test -Dtest=Rn005NotaFiscalTest`
  - **Commit:** `10a181b`

- [x] **T-016** — Passo 4: duplicatas
  - **Objetivo:** chave data + categoria + fornecedor + descrição + valor (escala 2;
    `tem_nota_fiscal` fora da chave); entre as despesas que passaram nos passos 1 a 3, a primeira
    ocorrência segue, as seguintes → `DUPLICATA`.
  - **Atende:** RN-008, AMB-011, D-001 (nota antes de duplicata; `tem_nota_fiscal` fora da
    chave).
  - **Depende de:** T-015.
  - **Concluída quando:** `Rn008DuplicatasTest` passa: `d-006` + `d-007` → segunda `DUPLICATA`;
    terceira ocorrência também; fornecedor diferente ou valor 54,91 → não é duplicata; as duas
    cópias de `d-004` nas duas ordens, com os resultados da seção 7.2 (nota verificada antes da
    duplicata: recusa por falta de nota não impede que uma ocorrência com nota seja avaliada);
    `id` repetido continua `DADOS_INVALIDOS` e não `DUPLICATA`.
  - **Verificar:** `mvn test -Dtest=Rn008DuplicatasTest`
  - **Commit:** `57e21d8`

- [x] **T-017** — Passagem A: ordem das etapas e primeiro motivo
  - **Objetivo:** consolidar as etapas das T-009 a T-016 em **uma lista ordenada declarada em um
    só lugar**: cada etapa responde "segue" ou "recusa com este motivo"; a primeira recusa
    encerra a despesa; despesa recusada não consome saldo. A lista usa o `RegistroDeIds` (T-010)
    como etapa 1b, consultado para toda despesa antes dos demais campos.
  - **Atende:** seção 8 da spec (passos 1 a 4), AMB-015, AMB-019, RN-012 e AMB-018 (integração do
    `id` repetido), D-001; DT-001.
  - **Depende de:** T-010, T-011, T-012, T-016.
  - **Concluída quando:** `OrdemDasRegrasSecao8Test` (parte passagem A) passa: `id` repetido
    antes de duplicata; nota antes de duplicata; competência antes de categoria; despesa fora do
    período e sem nota → `FORA_DA_COMPETENCIA`; só um motivo por despesa; validação do arquivo
    antes do passo 1; primeira `d-008` fora do período (`FORA_DA_COMPETENCIA`) e segunda de 07/07
    20,00 → segunda `DADOS_INVALIDOS` por `id` repetido, e a recusa da primeira não libera o `id`.
  - **Verificar:** `mvn test -Dtest=OrdemDasRegrasSecao8Test`
  - **Commit:** `a9ae08d`

### Passagem B (viagem) e passagem C (limite e saldo)

- [x] **T-018** — Passagem B: consistência da condição de viagem
  - **Objetivo:** agrupar as despesas que sobreviveram à passagem A por categoria e data; se
    `em_viagem` diverge dentro de um grupo, todo o grupo → `VIAGEM_INCONSISTENTE`
    (independentemente da posição no arquivo), antes de qualquer saldo ser consumido;
    `limite_aplicado` nulo nessas despesas.
  - **Atende:** RN-006, AMB-007, AMB-009; seção 8 passo 5 (primeira metade); DT-001.
  - **Depende de:** T-017.
  - **Concluída quando:** `Rn006ViagemTest` (parte conflito) passa: duas despesas de
    alimentação no mesmo dia, uma com `em_viagem` verdadeiro e outra falso → ambas recusadas;
    conflito detectado também quando a divergente vem depois no arquivo; despesa recusada antes do
    passo 5 não entra no grupo; categorias ou datas diferentes não conflitam.
  - **Verificar:** `mvn test -Dtest=Rn006ViagemTest`
  - **Commit:** `6185206`

- [x] **T-019** — Passagem C: limite normal ou ampliado e hospedagem
  - **Objetivo:** determinar o limite (base, × 1,50 em viagem, × `quantidade_diarias` em
    hospedagem) e aplicar hospedagem despesa a despesa (sem saldo compartilhado), com
    `LIMITE_EXCEDIDO` e aprovação parcial quando excede.
  - **Atende:** RN-003, RN-004, RN-006, AMB-003, AMB-004, AMB-008, AMB-017; seção 8 passos 5 e 6.
  - **Depende de:** T-002, T-018.
  - **Concluída quando:** `Rn003HospedagemPorDiariaTest` (parte limite), `Rn004ReembolsoParcialTest`
    e `Rn006ViagemTest` (parte limite) passam: `d-010` sem campo → 250,00 aprovado e 230,00
    recusado; com `quantidade_diarias = 2` → 480,00 integral; 800,00 com 3 diárias → 750,00 e
    50,00; hospedagem em viagem com uma diária → teto 375,00 e com duas → 750,00;
    `limite_aplicado` preenchido; `d-011` sem inferir viagem; `em_viagem` ausente = falso; valores
    exatos de cada caso conferidos contra as tabelas 7.1 e 7.2 da spec.
  - **Verificar:** `mvn test -Dtest=Rn003HospedagemPorDiariaTest,Rn004ReembolsoParcialTest,Rn006ViagemTest`
  - **Commit:** `59d434a`

- [x] **T-020** — Saldo diário de alimentação
  - **Objetivo:** consumir o saldo de 60,00 por data, na ordem do arquivo, só por despesas
    elegíveis, sem acúmulo entre dias; saldo insuficiente → aprovação parcial; saldo zerado →
    `SALDO_DIARIO_ESGOTADO`. Em viagem, saldo de 90,00. Mecanismo genérico por (categoria, data).
  - **Atende:** RN-001, RN-004, RN-006 (alimentação em viagem), AMB-001, AMB-002, AMB-016
    (nenhuma regra por dia da semana ou plantão); seção 8 passo 6.
  - **Depende de:** T-019.
  - **Concluída quando:** `Rn001AlimentacaoSaldoDiarioTest`, `Rn004ReembolsoParcialTest` e `Rn006ViagemTest` (parte saldo) passam:
    `d-001` (72,50) recebe 60,00 e recusa 12,50; `d-002` do mesmo dia recebe 0,00
    (`SALDO_DIARIO_ESGOTADO`); ordem trocada → 38,00 e 22,00; `d-006` com saldo restante 5,10;
    dia seguinte sem acúmulo; 60,00 integral e 60,01 parcial; `d-014` (61,00) → 60,00 e 1,00;
    `d-012` (sábado/plantão) sem tratamento especial; em viagem `d-001` + `d-002` → 72,50 e
    17,50; `d-014` (61,00) com `em_viagem` verdadeiro → 61,00 integral (saldo de 90,00, tabela 7.2);
    `aprovado + recusado = original`; despesa recusada por `id` repetido (T-010, T-017) não
    consome saldo: a seguinte do mesmo dia recebe o saldo como se ela não existisse.
  - **Verificar:** `mvn test -Dtest=Rn001AlimentacaoSaldoDiarioTest,Rn004ReembolsoParcialTest,Rn006ViagemTest`
  - **Commit:** `c04bf7e`

- [x] **T-021** — Saldo diário de transporte urbano
  - **Objetivo:** aplicar o saldo de 80,00 por data a transporte, independente do de alimentação.
  - **Atende:** RN-002, RN-004, RN-006 (120,00 em viagem), AMB-001, AMB-002.
  - **Depende de:** T-020.
  - **Concluída quando:** `Rn002TransporteSaldoDiarioTest` passa: `d-003` recebe 80,00 (parcial,
    com nota dispensada em 100,00); 50,00 + 50,00 no mesmo dia → 50,00 e 30,00; saldo de
    alimentação e de transporte do mesmo dia independentes; `d-003`/`d-004` em viagem conforme a
    spec; estorno do mesmo dia não abate (conferido junto com T-012); despesa de transporte
    recusada por `id` repetido não consome saldo.
  - **Verificar:** `mvn test -Dtest=Rn002TransporteSaldoDiarioTest`
  - **Commit:** `6d91dfc`

- [x] **T-022** — Passo 7: registro, status, motivo e totais
  - **Objetivo:** montar um `ResultadoDespesa` por despesa, na posição original; `status`
    integral se e só se sem motivo, parcial ou recusada com exatamente um `Motivo`; calcular
    contagens e totais (`total_aprovado`, `total_recusado`, `total_estornos_ignorados`). Ligar
    as passagens A, B e C ao `Processador` (que deixa de lançar `UnsupportedOperationException`
    para lista não vazia) e **centralizar os textos de descrição dos motivos** em um só lugar
    (DT-010), sem mudar o texto de nenhum motivo.
  - **Atende:** RN-013, RN-004, AMB-019; seção 8 passo 7; DT-001 (as passagens ligadas), DT-010.
  - **Depende de:** T-021.
  - **Concluída quando:** `Rn013IntegridadeDoResultadoTest` passa: mesma quantidade e ordem de
    resultados que a entrada; `aprovada_integral` com lista de motivos vazia; os demais com um
    motivo; contagens somam o total; para despesa positiva `aprovado + recusado = original`;
    totais batem com a soma das linhas; duas execuções idênticas dão o mesmo resultado; com `id`
    repetido, cada ocorrência aparece uma vez na saída, em ordem, inclusive a segunda `d-008`
    (`DADOS_INVALIDOS`, aprovado 0,00) depois da primeira (`FORA_DA_COMPETENCIA`); despesa de
    valor ilegível ou de tamanho extremo (T-011) + `d-006` → `total_aprovado` 54,90,
    `total_recusado` 0,00, `aprovadas_integralmente` 1, `recusadas` 1; `total_estornos_ignorados`
    soma os estornos (`d-009` → −45,00; −0,005 → −0,01) e não inclui valor zero, valor não lido
    nem valor de tamanho extremo (T-011, T-012); nenhuma entrada válida chega a
    `UnsupportedOperationException`; arquivo com despesas válidas e recusadas misturadas mantém a
    ordem e o motivo de cada uma; o **exemplo oficial completo** confere, para cada um dos 14 `id`,
    status, valores aprovado e recusado, `limite_aplicado`, motivo e `em_viagem` da tabela 7.1, e os
    totais 3 / 4 / 7, 585,43, 1276,41 e −45,00, escritos à mão; os textos de descrição dos
    motivos vivem em um só lugar e nenhum passo monta texto por conta própria (DT-010).
  - **Verificar:** `mvn test -Dtest=Rn013IntegridadeDoResultadoTest`
  - **Commit:** `411b373`

- [x] **T-023** — Ordem das regras de ponta a ponta no núcleo
  - **Objetivo:** fechar o teste transversal da seção 8 com as três passagens ligadas.
  - **Atende:** seção 8 (todos os passos), AMB-015, AMB-019; RN-005, RN-008, RN-006, RN-012.
  - **Depende de:** T-022.
  - **Concluída quando:** `OrdemDasRegrasSecao8Test` completo passa: nota antes de limite (`d-004`
    recusada, não 80,00); recusadas não consomem saldo; viagem verificada no grupo inteiro antes de
    consumir saldo; primeiro impedimento define o motivo; `id` repetido antes de tudo.
  - **Verificar:** `mvn test -Dtest=OrdemDasRegrasSecao8Test`
  - **Commit:** `60c979b`

## Fase 4 — Escritor, CLI e exemplo oficial

- [x] **T-024** — Escritor de saída
  - **Objetivo:** serializar `ResultadoGeral` com `JsonGenerator` (`WRITE_BIGDECIMAL_AS_PLAIN`)
    no formato da seção 4.2: ordem fixa de campos, duas casas decimais, `null` onde a spec manda,
    avisos, totais, UTF-8; bytes gerados em memória antes de qualquer gravação.
  - **Atende:** seção 4.2 da spec, RN-013 (determinismo), RN-011 (duas casas); DT-003, DT-006.
  - **Depende de:** T-003.
  - **Concluída quando:** `EscritorDeSaidaTest` passa: texto `60.00` e `0.00` (não `60`); ordem dos
    campos igual à seção 4.2; `valor_original` e `limite_aplicado` `null` quando nulos; acentos em
    UTF-8; resultados na ordem da entrada; duas serializações iguais byte a byte; lista vazia
    serializa `resultados: []`.
  - **Verificar:** `mvn test -Dtest=EscritorDeSaidaTest`
  - **Commit:** `3a142b2`

- [x] **T-025** — CLI: argumentos e uso incorreto
  - **Objetivo:** classe da CLI que recebe os argumentos e **devolve um inteiro** (testável sem
    nova JVM; `main` só chama e sai). Contrato `calcular --input despesas.json --output
    resultado.json`. Argumento faltando, desconhecido ou comando diferente de `calcular` →
    mensagem de uso em `stderr`, código 2.
  - **Atende:** DT-007; contrato CLI do `DESAFIO.md`/`CLAUDE.md`.
  - **Depende de:** T-001.
  - **Concluída quando:** `CliTest` (parte uso) passa: sem argumentos, sem `--input`, sem
    `--output`, opção desconhecida e comando inexistente → código 2 e mensagem em `stderr`; nada
    criado em disco.
  - **Verificar:** `mvn test -Dtest=CliTest`
  - **Commit:** `6476004`

- [x] **T-026** — CLI: leitor + núcleo + escritor e códigos de saída
  - **Objetivo:** ligar os quatro blocos: ler, calcular, serializar e só então gravar. Código 0
    em sucesso (inclusive com despesas recusadas e com lista vazia); 1 para entrada inexistente,
    ilegível ou inválida no nível do arquivo (nenhum arquivo de saída criado, mensagem legível em
    `stderr`); 3 para erro de gravação (diretório de saída inexistente) e exceção inesperada;
    saída existente é sobrescrita; sem pilha de chamadas para o usuário.
  - **Atende:** RN-012 (nenhum resultado em erro de arquivo), RN-013, DT-006, DT-007, PD-4, PD-5,
    PD-7; confirmação 3 da D-002.
  - **Depende de:** T-006, T-007, T-023, T-024, T-025.
  - **Concluída quando:** `CliTest` (integração, `@TempDir`, inclusive diretório com espaço no
    nome) passa: entrada válida → 0 e arquivo gravado; `despesas: []` → 0 e arquivo gravado;
    arquivo inexistente → 1; JSON ilegível, chave repetida, `competencia` inválida, `colaborador.id`
    numérico, `periodo` não objeto → 1 e nenhuma saída criada; diretório de saída inexistente → 3;
    saída existente sobrescrita; a entrada nunca é alterada.
  - **Verificar:** `mvn test -Dtest=CliTest`
  - **Commit:** `2790e1f`

- [x] **T-027** — Exemplo oficial de ponta a ponta com resultado escrito à mão
  - **Objetivo:** escrever **à mão**, a partir da tabela 7.1 da spec (nunca gerado pelo programa),
    o resultado esperado de `exemplos/despesas-exemplo.json` em `src/test/resources`; teste de
    ponta a ponta pela CLI, lendo o exemplo do repositório sem cópia; comparação por valor
    (`compareTo` nos números) e verificação textual de `60.00` e `0.00`.
  - **Atende:** seção 7.1 e critério 1 da seção 9; RN-001 a RN-013 (integração); RN-013.
  - **Depende de:** T-026.
  - **Concluída quando:** `ExemploOficialTest` passa: 14 resultados na ordem; 3 integrais, 4
    parciais, 7 recusadas; `total_aprovado` 585,43; `total_recusado` 1276,41;
    `total_estornos_ignorados` −45,00; nenhum aviso; cada despesa com status, valores e código de
    motivo da tabela 7.1; propriedades: `aprovado + recusado = original` e soma dos positivos
    1861,84 = 585,43 + 1276,41; duas execuções dão o mesmo arquivo.
  - **Verificar:** `mvn test -Dtest=ExemploOficialTest`
  - **Commit:** `1abfeb5`

## Fase 5 — Casos de borda e fechamento

- [x] **T-028** — Varredura da tabela 7.2: uma linha, um teste
  - **Objetivo:** conferir linha por linha as tabelas 7.1 e 7.2 da spec (incluindo as 11 linhas
    acrescentadas pela D-002 e as 2 do complemento) e **criar os testes que faltarem**, nomeados
    com o rótulo da linha; parametrizados quando só os dados mudam. Qualquer linha que revele
    comportamento não previsto na spec: parar e avisar, não implementar.
  - **Atende:** seção 7.2, critério 5 da seção 9; RN-001 a RN-013; D-001; D-002 (PD-1 a PD-7 e
    confirmações 1 a 4) e complemento.
  - **Depende de:** T-027.
  - **Concluída quando:** existe pelo menos um teste por linha da 7.2, listados na matriz de
    cobertura abaixo (coluna Teste preenchida); `mvn test` passa por inteiro.
  - **Verificar:** `mvn test`
  - **Commit:** `41399d4`

- [x] **T-029** — Execução por regra (`@Tag`) e propriedades gerais
  - **Objetivo:** garantir que cada `RN-001` a `RN-013` roda e passa isoladamente por tag e que as
    propriedades transversais estão testadas (cada despesa uma vez na saída; só o primeiro
    impedimento é informado). Sem teste automático de guarda arquitetural (DT-009): a conferência é
    pela matriz e pela execução por tag.
  - **Atende:** critério final da seção 9 (cada regra com teste que cita o ID); DT-009.
  - **Depende de:** T-028.
  - **Concluída quando:** `mvn test -Dgroups=RN-001` … `-Dgroups=RN-013` executam ao menos um teste
    cada e passam; matriz de cobertura sem célula vazia.
  - **Verificar:** `mvn test -Dgroups=RN-001` (repetir de 001 a 013)
  - **Commit:** `639e5e2`
  - **Evidência (2026-12-05, Java 21):** `mvn test -Dgroups=RN-001` ... `RN-013` executaram, cada uma, ao menos um teste e passaram sem falhas nem erros: RN-001 38, RN-002 25, RN-003 94, RN-004 86, RN-005 49, RN-006 57, RN-007 56, RN-008 33, RN-009 54, RN-010 43, RN-011 105, RN-012 397, RN-013 59 testes. Suíte completa: 846 testes.

- [x] **T-030** — Jar executável e documentação de uso
  - **Objetivo:** confirmar `mvn package` e `java -jar target/motor-reembolso.jar calcular --input
    ... --output ...` com o exemplo oficial; atualizar o `README.md` com como compilar, testar e
    rodar; no `CLAUDE.md`, trocar os comandos "previstos" pelos comandos verificados e remover o
    aviso (commit `docs(...)`).
  - **Atende:** critério de execução "sem intervenção" da rubrica; DT-008.
  - **Depende de:** T-029.
  - **Concluída quando:** a partir de um clone limpo, os comandos do README geram um
    `resultado.json` igual ao esperado de T-027; `CLAUDE.md` sem a marca "previstos".
  - **Verificar:** `mvn clean package` · `java -jar target/motor-reembolso.jar calcular --input exemplos/despesas-exemplo.json --output resultado.json`
  - **Commit:** `94bbb37`
  - **Evidência (2026-12-05, Java 21):** `mvn clean verify`: 846 testes, 0 falhas, BUILD SUCCESS; `java -jar target/motor-reembolso.jar calcular --input exemplos/despesas-exemplo.json --output <saída>` terminou com código 0 e a saída conferiu com `src/test/resources/exemplo-oficial-esperado.json` (14 ids na ordem; totais 585,43 / 1276,41 / −45,00). Códigos pelo jar: sem argumentos, sem `--output` e comando errado → 2; entrada inexistente e JSON ilegível → 1 (sem saída); diretório de saída inexistente → 3; lista vazia → 0.

---

## Fase 6 — Envelope: política v4 e moedas (Desafio 2)

**Base desta fase:** `spec.md` 2.0, `DECISIONS.md` D-005 e D-006, `plan.md` 1.4. A mudança entrou
nesta ordem: spec 2.0, `DECISIONS.md`, estas tasks, plano 1.4, e só então o código. Os arquivos do
envelope estão em `exemplos/envelope/` (`00-ENVELOPE-LACRADO.md`, `politica-v4.json`, `cambio.json`,
`despesas-envelope.json`, `despesas-envelope-cc-desconhecido.json`). Requisitos obrigatórios A (política
por centro de custo, T-031 a T-034) e B (moedas, T-035 a T-037); CLI, aceite e documentação em
T-038 a T-040. O item C (aprovação manual) está **fora de escopo** (spec, seção 3).

**Convenções desta fase.** Valem as da fase anterior, mais: (1) sem arquivo de política e de câmbio o
sistema tem de produzir exatamente os resultados da spec 1.4: **nenhum teste das RN-001 a RN-013, do
exemplo oficial e da tabela 7.2 muda de resultado esperado**; as únicas alterações em testes antigos
são as listadas na D-005 ("O que isso invalidou"); (2) os resultados esperados dos arquivos do
envelope são escritos **à mão** a partir das tabelas 7.3.1 a 7.3.3 da spec, nunca gerados pelo
programa; (3) o **commit** de cada task fica a cargo do autor (instrução de 2026-12-06: o agente não
executa `git add` nem `git commit`); no campo **Commit** vale "a fazer pelo autor" até o hash existir.

- [x] **T-031** — Política por categoria no núcleo (limites vindos de dados, v3 preservada)
  - **Objetivo:** generalizar a `Politica` de três categorias fixas para um conjunto de regras por
    categoria (`limite` ≥ 0 e `periodicidade` `dia` ou `diaria`), mantendo `Politica.v3()` e a API usada
    pelos testes do Desafio 1; criar `PoliticaDeReembolso` (política `padrao` + tabelas por centro de
    custo, com a categoria não declarada caindo no padrão); fazer `LimiteDaDespesa`, `PassagemC`,
    `ValidacaoDeCategoria` e os textos de motivo decidirem pela regra da categoria, e não por um enum
    fixo; limite `0.00` é categoria não reembolsável (passo 2, sem `limite_aplicado`); a categoria
    `representacao` passa pelo mesmo caminho do saldo diário.
  - **Atende:** RN-001 a RN-003, RN-005, RN-006, RN-009, RN-014 (modelo), RN-016; AMB-025, AMB-026,
    AMB-027, AMB-028; D-005; plan DT-013.
  - **Depende de:** T-030.
  - **Concluída quando:** `PoliticaDeReembolsoTest`, `Rn016RepresentacaoTest` e `Rn009CategoriasTest`
    passam, e **toda a suíte do Desafio 1 passa sem alteração de resultado esperado**: política v3 com
    os mesmos números (90, 120, 375); categoria com limite 0,00 recusada por `CATEGORIA_NAO_REEMBOLSAVEL`
    no passo 2; `representacao` com saldo diário (340 → 300 e 40; 200 + 200 → 200 e 100; viagem 450); categoria
    que a tabela do centro não declara cai no padrão; centro desconhecido devolve o padrão.
  - **Verificar:** `mvn test -Dtest=PoliticaDeReembolsoTest,Rn016RepresentacaoTest,Rn009CategoriasTest` · `mvn test`
  - **Commit:** `e4bf5af` (implementação concluída em 2026-12-06; `sdd-reviewer` APROVADO na 2ª revisão; `mvn test`: 871 testes, 0 falhas)

- [x] **T-032** — Leitor do arquivo de política (`politica-v4.json`)
  - **Objetivo:** ler o JSON da seção 4.3 da spec (pelos tokens do Jackson, com chave repetida detectada
    e números lidos como `BigDecimal` pelo texto, com a classificação de tamanho da D-003) e montar a
    `PoliticaDeReembolso`; qualquer descumprimento do formato é `ErroDeEntrada` com mensagem legível.
  - **Atende:** seção 4.3; RN-012 (arquivo de política inválido), RN-014, AMB-028, AMB-036, AMB-038, AMB-039; D-005.
  - **Depende de:** T-031.
  - **Concluída quando:** `LeitorDePoliticaTest` passa: o `exemplos/envelope/politica-v4.json` real
    é lido e dá os limites da tabela (alimentação 60/75/90/45, hospedagem 250/0,00/400/herdada,
    representação 300; limiar 100,00; fator 1,50); arquivo ilegível, chave repetida, `moeda_base` ≠ `BRL`,
    limite negativo, limite com três casas, `periodicidade` inválida, `hospedagem` com `dia`, outra categoria com
    `diaria`, categorias que só diferem na caixa, campos obrigatórios ausentes, percentual não inteiro,
    limiar zero, número de tamanho extremo, `vigencia` inválida → `ErroDeEntrada`; `observacao` e campos
    desconhecidos ignorados; arquivo inexistente → `ErroDeEntrada`.
  - **Verificar:** `mvn test -Dtest=LeitorDePoliticaTest`
  - **Commit:** `e4bf5af`

- [x] **T-033** — Centro de custo na entrada e seleção da política, com aviso
  - **Objetivo:** o leitor da entrada passa a ler `colaborador.centro_custo` (valor bruto); o núcleo
    escolhe a política aplicada do arquivo inteiro antes do passo 1 (`PoliticaDeReembolso`), usa-a nas
    passagens A e C, e emite o aviso `CENTRO_CUSTO_SEM_POLITICA` quando a política tem centros cadastrados e o
    centro é desconhecido ou não informado. `Processador` passa a receber a `PoliticaDeReembolso` (o construtor
    com `Politica` continua, para a v3).
  - **Atende:** RN-014, RN-012 (centro de custo nunca invalida), AMB-023, AMB-024; D-005.
  - **Depende de:** T-031.
  - **Concluída quando:** `Rn014PoliticaPorCentroDeCustoTest` e `LeitorDeEntradaTest` passam:
    `CC-COMERCIAL` alimentação 95,00 → 90,00 e 5,00; `CC-ADM` → 45,00 e 50,00; hospedagem de `CC-ADM`
    cai no padrão (250,00); `CC-SUPORTE-N2` usa o padrão e emite o aviso; centro ausente, `null`, `""`, `7`
    e `cc-comercial` → padrão e aviso; sem política com centros, nenhum aviso e o centro é ignorado;
    política sem centros cadastrados nunca avisa; o leitor entrega `centro_custo` bruto (ausente, nulo, texto, outro).
  - **Verificar:** `mvn test -Dtest=Rn014PoliticaPorCentroDeCustoTest,LeitorDeEntradaTest`
  - **Commit:** `e4bf5af`

- [x] **T-034** — Aceite do requisito A com o arquivo real do envelope
  - **Objetivo:** provar, com o `exemplos/envelope/politica-v4.json` lido de verdade, que o requisito A
    funciona de ponta a ponta no núcleo e que nenhum limite da v4 está no programa.
  - **Atende:** RN-009, RN-014, RN-016; AMB-023 a AMB-028; D-005.
  - **Depende de:** T-032, T-033.
  - **Concluída quando:** `Rn014ArquivoRealDoEnvelopeTest` passa:
    `CC-ENG-PLATAFORMA` hospedagem (100,00 com nota e 690,00 sem nota) → `CATEGORIA_NAO_REEMBOLSAVEL`,
    `limite_aplicado` nulo; `representacao` em `CC-COMERCIAL` (300,00) e recusada em `CC-ENG-PLATAFORMA`, `CC-ADM`
    e centro desconhecido; `CC-COMERCIAL` transporte 150,00 e hospedagem 400,00; a mesma despesa no mesmo
    centro com uma cópia do arquivo de política em que um limite foi mudado dá outro resultado (nenhum limite
    fixo no código).
  - **Verificar:** `mvn test -Dtest=Rn014ArquivoRealDoEnvelopeTest`
  - **Commit:** `e4bf5af`

- [x] **T-035** — Tabela de câmbio e leitor do arquivo de câmbio (`cambio.json`)
  - **Objetivo:** `TabelaDeCambio` no núcleo (busca da cotação de uma moeda: a da data, ou a mais
    recente anterior), e o leitor do JSON da seção 4.3 (mesmas garantias de leitura do leitor da política).
  - **Atende:** seção 4.3, RN-015, AMB-030, AMB-031, AMB-032; D-006.
  - **Depende de:** T-030.
  - **Concluída quando:** `TabelaDeCambioTest` e `LeitorDeCambioTest` passam: cotação exata (EUR 14/07 = 5,93);
    sábado 18/07 usa 17/07; domingo; 31/07 usa 28/07; antes da primeira cotação (10/07) → vazio; moeda ausente (GBP) → vazio; moeda que
    falta numa data usa a anterior da própria moeda; tabela vazia; o `exemplos/envelope/cambio.json` real é lido
    (12 datas); taxa zero, negativa, de texto ou de tamanho extremo, data inválida, moeda em minúsculas ou
    `BRL`, `moeda_base` ≠ `BRL`, chave repetida, ilegível e inexistente → `ErroDeEntrada`.
  - **Verificar:** `mvn test -Dtest=TabelaDeCambioTest,LeitorDeCambioTest`
  - **Commit:** `e4bf5af`

- [x] **T-036** — Campo `moeda` e conversão no passo 1
  - **Objetivo:** ler `moeda` (valor bruto), validá-la (passo 1a), converter para reais no passo 1 (depois
    do valor zero, antes do estorno) com dois arredondamentos, e fazer nota fiscal, estorno, duplicata
    (chave com moeda e valor na moeda), limites, saldos e totais trabalharem em reais; despesa recusada antes da
    conversão em moeda estrangeira sai com `valor_original` nulo. `Processador` recebe a `TabelaDeCambio`.
  - **Atende:** RN-015, RN-005, RN-008, RN-010, RN-011, RN-012; AMB-029, AMB-031, AMB-033, AMB-034, AMB-035; D-006.
  - **Depende de:** T-033, T-035.
  - **Concluída quando:** `Rn015MoedaEConversaoTest` passa com as cotações do `cambio.json`: sem `moeda`,
    `BRL` e `brl` sem conversão e sem campo de câmbio; 22,00 EUR em 14/07 = 130,46; 14,50 EUR = 85,26; 40,00 USD = 220,00 e
    recusada por nota; sábado usa a cotação anterior; GBP → `COTACAO_INDISPONIVEL` com `valor_original` nulo; EUR sem
    arquivo de câmbio; `moeda` `eur` vale EUR; `EURO`, `""`, `null`, `5`, `true` → `DADOS_INVALIDOS`; 10,005 EUR × 5,00 = 50,05 e
    10,01 × 5,75 = 57,56; converte para zero → `DADOS_INVALIDOS`; estorno em EUR → −50,00 em `total_estornos_ignorados`; duplicata em
    EUR; EUR e USD iguais não são duplicata; limite e saldo em reais; ordem (GBP fora do período →
    `COTACAO_INDISPONIVEL`); nota em reais.
  - **Verificar:** `mvn test -Dtest=Rn015MoedaEConversaoTest`
  - **Commit:** `e4bf5af`

- [x] **T-037** — Saída: campos de câmbio e códigos novos
  - **Objetivo:** o escritor grava `moeda`, `valor_na_moeda`, `taxa_cambio` e `data_cotacao` só em
    despesa de moeda estrangeira, depois de `valor_original`; os códigos `COTACAO_INDISPONIVEL` e
    `CENTRO_CUSTO_SEM_POLITICA` saem como o nome do enum; a saída de despesa em reais fica idêntica à da 1.4.
  - **Atende:** seção 4.2, RN-013, AMB-035; D-006.
  - **Depende de:** T-036.
  - **Concluída quando:** `EscritorDeSaidaCambioTest` e `EscritorDeSaidaTest` passam: `EscritorDeSaidaTest` e
    `ExemploOficialTest` inalterados; despesa em EUR traz os quatro campos na ordem; despesa sem cotação traz `taxa_cambio` e `data_cotacao`
    nulos; despesa em BRL não traz nenhum; duas serializações iguais byte a byte; acentos em UTF-8.
  - **Verificar:** `mvn test -Dtest=EscritorDeSaidaCambioTest,EscritorDeSaidaTest,ExemploOficialTest`
  - **Commit:** `e4bf5af`

- [x] **T-038** — CLI: `--politica` e `--cambio`
  - **Objetivo:** os dois argumentos opcionais (qualquer ordem, cada um uma vez, caminhos com espaço),
    leitura dos arquivos antes de examinar qualquer despesa, política v3 embutida e câmbio vazio quando faltam, código 1 para arquivo
    de política ou de câmbio inexistente ou inválido (nada gravado), código 2 para uso incorreto (opção repetida, sem valor,
    `--output` igual a `--input`, a `--politica` ou a `--cambio`).
  - **Atende:** DT-007, AMB-036, RN-012; D-005, D-006.
  - **Depende de:** T-032, T-037.
  - **Concluída quando:** `CliTest` (inalterado nos resultados) e `CliEnvelopeTest` passam: sem as opções, o exemplo oficial dá a saída
    da 1.4; com as duas opções os arquivos do envelope dão código 0 e a saída certa; política ausente, ilegível ou inválida → 1 sem
    saída; câmbio idem; `--politica` sem valor, repetida, igual a `--output` → 2; a nova linha de uso consta em `USO`
    (que o jar rode com ela é verificado na T-040).
  - **Verificar:** `mvn test -Dtest=CliTest,CliEnvelopeTest`
  - **Commit:** `e4bf5af`

- [x] **T-039** — Aceite do envelope com resultados escritos à mão e regressão do Desafio 1
  - **Objetivo:** conferir de ponta a ponta, pela CLI, os dois arquivos de despesas do envelope e o exemplo
    oficial com a política v4 contra os resultados das tabelas 7.3.1, 7.3.2 e 7.3.3 da spec, escritos à
    mão em `src/test/resources`; conferir que sem argumentos o exemplo oficial continua dando a seção 7.1.
  - **Atende:** seção 7.3, critérios novos da seção 9; RN-014, RN-015, RN-016; D-005, D-006.
  - **Depende de:** T-034, T-038.
  - **Concluída quando:** `EnvelopeV4Test` passa: `despesas-envelope.json` (10 despesas; 2 / 5 / 3; 1143,26; 1314,26; 0,00; sem avisos), `despesas-envelope-cc-desconhecido.json`
    (4 despesas; 2 / 1 / 1; 373,76; 250,00; um aviso) e o exemplo oficial com a v4 (14; 5 / 2 / 7; 351,43; 1510,41; −45,00; sem avisos),
    cada despesa com status, valores, limite, motivo e campos de câmbio; a saída é determinística; `ExemploOficialTest` e toda a suíte do
    Desafio 1 passam.
  - **Verificar:** `mvn test -Dtest=EnvelopeV4Test,ExemploOficialTest` · `mvn clean verify`
  - **Commit:** `e4bf5af`

- [x] **T-040** — Documentação da fase e matriz de cobertura
  - **Objetivo:** README com os novos argumentos e arquivos, exemplos de execução com o envelope, matriz de
    cobertura (RN-014 a RN-016, AMB-023 a AMB-039, D-005, D-006), atualização do `CLAUDE.md` (a linha da
    `Politica` e as referências à spec 2.0), verificação do jar e do `mvn clean verify`.
  - **Atende:** critério de documentação da rubrica; DT-008; D-005, D-006.
  - **Depende de:** T-039.
  - **Concluída quando:** os comandos do README, rodados no jar, dão os resultados das seções 7.3.2 e 7.3.3 e o da
    seção 7.1; a matriz não tem célula vazia (exceto o hash do commit, a cargo do autor); `mvn clean verify` passa.
  - **Verificar:** `mvn clean verify` · `java -jar target/motor-reembolso.jar calcular --input exemplos/envelope/despesas-envelope.json --politica exemplos/envelope/politica-v4.json --cambio exemplos/envelope/cambio.json --output resultado-envelope.json`
  - **Commit:** `3e3cf94`
  - **Evidência (2026-12-06, Java 21):** `mvn clean verify`: 1051 testes, 0 falhas, BUILD SUCCESS. `java -jar target/motor-reembolso.jar calcular ...` terminou com código 0 e deu: `despesas-envelope.json` com `--politica` e `--cambio` do envelope, `total_aprovado` 1143.26, `total_recusado` 1314.26, `total_estornos_ignorados` 0.00; `despesas-envelope-cc-desconhecido.json`, 373.76 / 250.00 e o aviso `CENTRO_CUSTO_SEM_POLITICA`; exemplo oficial sem opções, 585.43 / 1276.41 / −45.00 (seção 7.1); exemplo oficial só com `--politica`, 351.43 / 1510.41 (7.3.1). Pelo jar: `calcular --input x` → 2 com a nova linha de uso; `--politica` inexistente → 1 sem saída gravada.

---

## Sequência de execução

T-001 → T-002 → T-003 → T-004 → T-005 → T-006 → T-007 → T-008 → T-009 → T-010 → T-011 → T-012 →
T-013 → T-014 → T-015 → T-016 → T-017 → T-018 → T-019 → T-020 → T-021 → T-022 → T-023 → T-024 →
T-025 → T-026 → T-027 → T-028 → T-029 → T-030 → T-031 → T-032 → T-033 → T-034 → T-035 → T-036 →
T-037 → T-038 → T-039 → T-040.

Podem ser feitas em paralelo, se necessário: T-024 e T-025 (dependem só de T-003 e T-001);
T-005/T-006 e T-004; T-035 e T-031 (dependem só de T-030).

## Cobertura

Preencha ao fechar cada fase. É a sua própria checagem de rastreabilidade — e é
exatamente a matriz que a correção vai montar. A coluna **Commit** recebe o hash depois da
implementação. Nomes de teste são as classes do `plan.md`, seção 6; os métodos seguem
`rnNNN_<caso>`.

### Regras de negócio

| Regra da spec | Task(s) | Teste (classe) | Commit |
|---|---|---|---|
| RN-001 Alimentação, saldo diário | T-020, T-029 | `Rn001AlimentacaoSaldoDiarioTest`, `PropriedadesGeraisTest` | `c04bf7e`, `639e5e2` |
| RN-002 Transporte, saldo diário | T-021, T-029 | `Rn002TransporteSaldoDiarioTest`, `PropriedadesGeraisTest` | `6d91dfc`, `639e5e2` |
| RN-003 Hospedagem por diária | T-009 (validação), T-019 (limite) | `Rn003HospedagemPorDiariaTest` | `b1a2560`, `59d434a` |
| RN-004 Reembolso parcial | T-019, T-020, T-021, T-029 | `Rn004ReembolsoParcialTest`, `PropriedadesGeraisTest` | `59d434a`, `c04bf7e`, `6d91dfc`, `639e5e2` |
| RN-005 Nota fiscal | T-015 | `Rn005NotaFiscalTest` | `10a181b` |
| RN-006 Viagem | T-018, T-019, T-020, T-021 | `Rn006ViagemTest` | `6185206`, `59d434a`, `c04bf7e`, `6d91dfc` |
| RN-007 Competência | T-008 (aviso), T-013 (data) | `Rn007CompetenciaTest` | `7b2e22b`, `2a6dbf6` |
| RN-008 Duplicatas | T-016 | `Rn008DuplicatasTest` | `57e21d8` |
| RN-009 Categorias | T-014 | `Rn009CategoriasTest` | `bc72d0f` |
| RN-010 Estornos | T-012 | `Rn010EstornosTest` | `ec1ac30` |
| RN-011 Arredondamento | T-004, T-006, T-011, T-012 | `Rn011ArredondamentoTest` | `5ef6d59`, `aac4437`, `66e1b22`, `ec1ac30` |
| RN-012 Validação da entrada | T-005, T-006, T-007, T-009, T-010, T-011, T-017, T-022, T-026 | `Rn012ValidacaoDaEntradaTest`, `LeitorDeEntradaTest`, `CliTest` | `d2a3012`, `aac4437`, `a4094bc`, `b1a2560`, `8f7da37`, `66e1b22`, `a9ae08d`, `411b373`, `2790e1f` |
| RN-013 Integridade do resultado | T-007, T-022, T-024, T-027, T-029 | `Rn013IntegridadeDoResultadoTest`, `EscritorDeSaidaTest`, `ExemploOficialTest`, `PropriedadesGeraisTest` | `a4094bc`, `411b373`, `3a142b2`, `1abfeb5`, `639e5e2` |
| RN-014 Política por centro de custo (spec 2.0) | T-031, T-032, T-033, T-034, T-038, T-039 | `PoliticaDeReembolsoTest`, `LeitorDePoliticaTest`, `Rn014PoliticaPorCentroDeCustoTest`, `Rn014ArquivoRealDoEnvelopeTest`, `CliEnvelopeTest`, `EnvelopeV4Test` | `e4bf5af` |
| RN-015 Moeda e conversão (spec 2.0) | T-035, T-036, T-037, T-038, T-039 | `TabelaDeCambioTest`, `LeitorDeCambioTest`, `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest`, `EscritorDeSaidaCambioTest`, `CliEnvelopeTest`, `EnvelopeV4Test` | `e4bf5af` |
| RN-016 Representação (spec 2.0) | T-031, T-034, T-039 | `Rn016RepresentacaoTest`, `Rn014ArquivoRealDoEnvelopeTest`, `EnvelopeV4Test` | `e4bf5af` |

Ampliações da spec 2.0 às RN-001 a RN-013 (as linhas acima ficam como foram fechadas no Desafio 1; os hashes abaixo são do autor):

| Regra ampliada na 2.0 | Task(s) da Fase 6 | Teste (classe) | Commit |
|---|---|---|---|
| RN-001, RN-002, RN-003, RN-006 (limites, periodicidade e fator vindos da política) | T-031, T-034, T-039 | `PoliticaDeReembolsoTest`, `Rn014ArquivoRealDoEnvelopeTest`, `EnvelopeV4Test` | `e4bf5af` |
| RN-005 (nota fiscal sobre o valor em reais) | T-036 | `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest` | `e4bf5af` |
| RN-008 (duplicata com moeda e valor na moeda) | T-036 | `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest` | `e4bf5af` |
| RN-009 (categoria vem da política do centro) | T-031, T-034 | `Rn009CategoriasTest`, `Rn014ArquivoRealDoEnvelopeTest`, `EnvelopeV4Test` | `e4bf5af` |
| RN-010 (estorno em moeda estrangeira, em reais) | T-036 | `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest` | `e4bf5af` |
| RN-011 (dois arredondamentos na conversão) | T-036 | `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest` | `e4bf5af` |
| RN-012 (`moeda`, `centro_custo`, arquivos de política e de câmbio inválidos) | T-032, T-033, T-035, T-036, T-038 | `LeitorDePoliticaTest`, `LeitorDeCambioTest`, `Rn014PoliticaPorCentroDeCustoTest`, `Rn015MoedaEConversaoTest`, `CliEnvelopeTest` | `e4bf5af` |
| RN-013 (campos de câmbio na saída; determinismo com os arquivos) | T-037, T-039 | `EscritorDeSaidaCambioTest`, `EnvelopeV4Test`, `CliEnvelopeTest` | `e4bf5af` |

### Ambiguidades e decisões

| Item | Task(s) | Teste (classe) | Commit |
|---|---|---|---|
| AMB-001, AMB-002 Saldo diário e ordem de consumo | T-020, T-021 | `Rn001...`, `Rn002...` | `c04bf7e`, `6d91dfc` |
| AMB-003 Reembolso parcial | T-019, T-020 | `Rn004ReembolsoParcialTest` | `59d434a`, `c04bf7e` |
| AMB-004 Diárias | T-009, T-019 | `Rn003HospedagemPorDiariaTest` | `b1a2560`, `59d434a` |
| AMB-005, AMB-006 Fronteira e falta de nota | T-015 | `Rn005NotaFiscalTest` | `10a181b` |
| AMB-007, AMB-008, AMB-009 Viagem, ampliação, conflito | T-018, T-019 | `Rn006ViagemTest` | `6185206`, `59d434a` |
| AMB-010 Data e fronteiras da competência | T-007, T-008, T-013 | `Rn007CompetenciaTest` | `a4094bc`, `7b2e22b`, `2a6dbf6` |
| AMB-011 Duplicata | T-016 | `Rn008DuplicatasTest` | `57e21d8` |
| AMB-012 Variações de categoria | T-014 | `Rn009CategoriasTest` | `bc72d0f` |
| AMB-013 Estornos | T-012 | `Rn010EstornosTest` | `ec1ac30` |
| AMB-014 Arredondamento | T-004, T-012 | `Rn011ArredondamentoTest` | `5ef6d59`, `ec1ac30` |
| AMB-015 Ordem entre regras | T-017, T-023 | `OrdemDasRegrasSecao8Test` | `a9ae08d`, `60c979b` |
| AMB-016 Dia da semana e plantão | T-020 | `Rn001AlimentacaoSaldoDiarioTest` (`d-012`) | `c04bf7e` |
| AMB-017 Hospedagem por despesa | T-019 | `Rn003HospedagemPorDiariaTest` | `59d434a` |
| AMB-018 Entrada inválida e `id` repetido | T-006, T-007, T-010, T-017, T-022 | `Rn012ValidacaoDaEntradaTest`, `LeitorDeEntradaTest` | `aac4437`, `a4094bc`, `8f7da37`, `a9ae08d`, `411b373` |
| AMB-019 Um motivo por despesa | T-017, T-022, T-029 | `OrdemDasRegrasSecao8Test`, `Rn013...`, `PropriedadesGeraisTest` | `a9ae08d`, `411b373`, `639e5e2` |
| AMB-020 Valor ilegível | T-011 | `Rn012ValidacaoDaEntradaTest` | `66e1b22` |
| AMB-021 Campos opcionais | T-009 | `Rn012ValidacaoDaEntradaTest` | `b1a2560` |
| AMB-022 Número de tamanho extremo (D-003) | T-006 (ajuste), T-011, T-012, T-022 | `LeitorDeEntradaTest`, `Rn012ValidacaoDaEntradaTest`, `Rn010EstornosTest`, `Rn013...` | `aac4437`, `66e1b22`, `ec1ac30`, `411b373` |
| D-003 (limites de tamanho dos números) | T-011, T-012, T-022 | `LeitorDeEntradaTest`, `Rn012...`, `Rn010...`, `Rn013...` | `66e1b22`, `ec1ac30`, `411b373` |
| D-004 (consistência de viagem também na hospedagem) | T-018 | `Rn006ViagemTest` (`rn006_hospedagem_tambem`) | `6185206` |
| D-001 (NF antes de duplicata; `id` repetido) | T-010, T-016, T-017 | `Rn008...`, `Rn012...`, `OrdemDasRegrasSecao8Test` | `8f7da37`, `57e21d8`, `a9ae08d` |
| D-002 PD-1 (valor ilegível) | T-011 | `Rn012ValidacaoDaEntradaTest` | `66e1b22` |
| D-002 PD-2 (opcionais) | T-005, T-009 | `Rn012...`, `LeitorDeEntradaTest` | `d2a3012`, `b1a2560` |
| D-002 PD-3 (`quantidade_diarias` inteiro) | T-005, T-009 | `Rn003...`, `LeitorDeEntradaTest` | `d2a3012`, `b1a2560` |
| D-002 PD-4 (chave repetida) | T-006, T-026 | `LeitorDeEntradaTest`, `CliTest` | `aac4437`, `2790e1f` |
| D-002 PD-5 (`competencia`) | T-007, T-008 | `Rn012...`, `Rn007...` | `a4094bc`, `7b2e22b` |
| D-002 PD-6 (empate negativo) | T-004, T-012 | `Rn011...`, `Rn010...` | `5ef6d59`, `ec1ac30` |
| D-002 PD-7 (lista vazia) | T-007, T-024, T-026 | `Rn012...`, `EscritorDeSaidaTest`, `CliTest` | `a4094bc`, `3a142b2`, `2790e1f` |
| D-002 confirmações 1 a 4 e complemento (estrutura) | T-007, T-009, T-011 | `Rn012...`, `Rn003...`, `Rn011...` | `a4094bc`, `b1a2560`, `66e1b22` |
| Exemplo oficial (tabela 7.1) | T-027 | `ExemploOficialTest` | `1abfeb5` |
| Tabela 7.2 completa | T-028 | `Tabela72VariacoesTest` (uma linha por método, tabela abaixo) | `41399d4` |
| AMB-023, AMB-024 Centro desconhecido, ausente ou inválido (aviso) | T-033 | `Rn014PoliticaPorCentroDeCustoTest`, `LeitorDeEntradaTest` | `e4bf5af` |
| AMB-025, AMB-026 Categoria não declarada; limite 0,00 | T-031, T-034 | `PoliticaDeReembolsoTest`, `Rn009CategoriasTest`, `Rn014ArquivoRealDoEnvelopeTest`, `EnvelopeV4Test` | `e4bf5af` |
| AMB-027 `representacao` | T-031 | `Rn016RepresentacaoTest` | `e4bf5af` |
| AMB-028 `periodicidade` como dado | T-031, T-032 | `PoliticaDeReembolsoTest`, `LeitorDePoliticaTest` | `e4bf5af` |
| AMB-029 Moeda ausente, `BRL`, minúscula, inválida | T-036 | `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest` | `e4bf5af` |
| AMB-030 Taxa de data sem cotação | T-035, T-036, T-039 | `TabelaDeCambioTest`, `Rn015MoedaEConversaoTest`, `EnvelopeV4Test` (e-004) | `e4bf5af` |
| AMB-031 Moeda sem cotação (`COTACAO_INDISPONIVEL`) | T-035, T-036 | `TabelaDeCambioTest`, `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest` | `e4bf5af` |
| AMB-032 Significado da taxa | T-035 | `LeitorDeCambioTest` | `e4bf5af` |
| AMB-033 Arredondamento da conversão | T-036 | `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest` | `e4bf5af` |
| AMB-034 Momento da conversão e base em reais | T-036 | `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest` | `e4bf5af` |
| AMB-035 Saída de despesa em moeda estrangeira | T-036, T-037 | `Rn015MoedaBordasTest`, `EscritorDeSaidaCambioTest`, `EnvelopeV4Test` | `e4bf5af` |
| AMB-036 Política e câmbio opcionais; erro de arquivo | T-032, T-038 | `LeitorDePoliticaTest`, `LeitorDeCambioTest`, `CliEnvelopeTest` | `e4bf5af` |
| AMB-037 Exemplo oficial com a v4 | T-031, T-039 | `PoliticaDeReembolsoTest`, `EnvelopeV4Test`, `CliEnvelopeTest` | `e4bf5af` |
| AMB-038 `vigencia` | T-032 | `LeitorDePoliticaTest` | `e4bf5af` |
| AMB-039 Inteiro e duas casas nos arquivos | T-032 | `LeitorDePoliticaTest` | `e4bf5af` |
| D-005 (política externa por centro de custo) | T-031 a T-034, T-038, T-039 | `PoliticaDeReembolsoTest`, `LeitorDePoliticaTest`, `Rn014...`, `CliEnvelopeTest`, `EnvelopeV4Test` | `c2d5dfd`, `e4bf5af` |
| D-006 (moedas e câmbio) | T-035 a T-039 | `TabelaDeCambioTest`, `LeitorDeCambioTest`, `Rn015...`, `EscritorDeSaidaCambioTest`, `EnvelopeV4Test` | `c2d5dfd`, `e4bf5af` |

### Tabela 7.2 da spec: uma linha, um teste (T-028)

Classe `Tabela72VariacoesTest` (pacote `reembolso.nucleo`), passando pelo leitor e pelo `Processador`. A linha NN da tabela 7.2 (numerada na ordem em que aparece na spec) é o método `rnRRR_linha_NN_...`, em que RRR é a regra principal da linha; no arquivo os métodos ficam agrupados por assunto.

| Linha | Caso da spec | Teste (método) |
|---|---|---|
| 1 | d-001/d-002 com ordem trocada | `rn001_linha_01_ordem_trocada` |
| 2 | d-001/d-002 em viagem | `rn006_linha_02_em_viagem` |
| 3 | d-001/d-002 conflito de viagem | `rn006_linha_03_conflito_de_viagem` |
| 4 | Hospedagens do mesmo dia em conflito de viagem | `rn006_linha_04_hospedagens_em_conflito` |
| 5 | d-014 em viagem | `rn006_linha_05_d014_em_viagem` |
| 6 | d-003/d-004 em viagem | `rn006_linha_06_d003_d004_em_viagem` |
| 7 | d-010 com 2 diárias | `rn003_linha_07_d010_duas_diarias` |
| 8 | d-010 com 2 diárias em viagem | `rn003_linha_08_d010_duas_diarias_em_viagem` |
| 9 | d-010 com 1 diária em viagem | `rn006_linha_09_d010_uma_diaria_em_viagem` |
| 10 | d-010 com quantidade inválida | `rn012_linha_10_quantidade_zero` |
| 11 | quantidade_diarias em alimentação | `rn003_linha_11_quantidade_em_alimentacao_ignorada` |
| 12 | d-011 com valor 33,335 | `rn011_linha_12_d011_33_335` |
| 13 | Valor 100,004 / 100,005 sem nota (transporte) | `rn005_linha_13_100_004_e_100_005` |
| 14 | d-007 com fornecedor diferente | `rn008_linha_14_fornecedor_diferente` |
| 15 | Terceira ocorrência idêntica a d-006 | `rn008_linha_15_terceira_ocorrencia` |
| 16 | Duas cópias de d-004, primeira sem nota, segunda com nota | `rn008_linha_16_copias_sem_nota_depois_com_nota` |
| 17 | Duas cópias de d-004, primeira com nota, segunda sem nota | `rn008_linha_17_copias_com_nota_depois_sem_nota` |
| 18 | Dois itens com o mesmo id d-006 e conteúdo diferente | `rn012_linha_18_mesmo_id_conteudo_diferente` |
| 19 | d-007 com id d-006 (conteúdo idêntico) | `rn012_linha_19_id_repetido_com_conteudo_identico` |
| 20 | Três itens com o mesmo id | `rn012_linha_20_tres_itens_mesmo_id` |
| 21 | Primeira ocorrência do id recusada por outro motivo | `rn012_linha_21_recusa_da_primeira_nao_libera_o_id` |
| 22 | Despesa em 01/07 e em 30/06 (alimentação) | `rn007_linha_22_fronteira_inicial` |
| 23 | Despesa em 31/07 e em 01/08 (alimentação) | `rn007_linha_23_fronteira_final` |
| 24 | Categoria Alimentacao | `rn009_linha_24_categoria_com_maiuscula` |
| 25 | Categoria alimentação (acento) | `rn009_linha_25_categoria_com_acento` |
| 26 | Valor 60,00 e 60,01 de alimentação (dias sem outras despesas) | `rn001_linha_26_fronteira_do_teto` |
| 27 | Dia com 20,00 e dia seguinte 100,00 (alimentação) | `rn001_linha_27_sem_acumulo` |
| 28 | Estorno e despesa no mesmo dia | `rn010_linha_28_estorno_e_despesa_no_mesmo_dia` |
| 29 | inicio posterior a fim | `rn012_linha_29_inicio_depois_de_fim` |
| 30 | competencia 2026-07 com fim 2026-08-05 | `rn007_linha_30_competencia_com_fim_em_agosto` |
| 31 | competencia 2026-07 com período 10/07 a 20/07 | `rn007_linha_31_periodo_parcial_sem_aviso` |
| 32 | Despesa sem valor legível (ausente, null ou "72.50") | `rn012_linha_32_valor_ilegivel` |
| 33 | em_viagem ausente, null ou texto (d-014) | `rn006_linha_33_em_viagem_variacoes` |
| 34 | descricao ou fornecedor ausente, null ou número (d-006) | `rn012_linha_34_descricao_e_fornecedor` |
| 35 | quantidade_diarias escrito como 2 e como 2.0 (d-010) | `rn003_linha_35_quantidade_inteira_e_decimal` |
| 36 | quantidade_diarias 2.0 ou null em alimentação (d-014) | `rn003_linha_36_quantidade_ignorada_em_alimentacao` |
| 37 | Chave repetida no mesmo objeto (dois valor na mesma despesa, com o mesmo valor) | `rn012_linha_37_chave_repetida` |
| 38 | competencia inválida (ausente, 2026-13, 2026-7 ou número) | `rn012_linha_38_competencia_invalida` |
| 39 | inicio igual a fim (15/07 a 15/07) | `rn007_linha_39_inicio_igual_a_fim` |
| 40 | Estorno com empate de arredondamento (−0,005) | `rn011_linha_40_estorno_com_empate` |
| 41 | Valor que arredonda para zero (0,004 ou −0,004) | `rn011_linha_41_valor_que_arredonda_para_zero` |
| 42 | Lista despesas vazia | `rn012_linha_42_lista_vazia` |
| 43 | Estrutura de colaborador e periodo inválida (ausente, null, texto ou lista) | `rn012_linha_43_estrutura_invalida` |
| 44 | colaborador.id inválido (ausente, null ou número 417) | `rn012_linha_44_colaborador_id_invalido` |
| 45 | valor de expoente extremo (1E999999999, -1E999999999, 1E-999999999, 1E-2147483648) | `rn012_linha_45_expoente_extremo` |
| 46 | valor exatamente nos limites (inteiro de 1.000 dígitos; 1E999; 0.001E1000; 1E-1000) | `rn012_linha_46_valor_exatamente_nos_limites` |
| 47 | valor imediatamente além dos limites (inteiro de 1.001 dígitos; 1E1000; 1E1001; 1E-1001; coeficiente de 1.001 dígitos) | `rn012_linha_47_valor_alem_dos_limites` |
| 48 | Despesa de tamanho extremo e despesa válida no mesmo arquivo (1E999999999 e d-006) | `rn012_linha_48_extremo_e_valida_no_mesmo_arquivo` |
| 49 | quantidade_diarias de tamanho extremo (1E1001) | `rn003_linha_49_quantidade_extrema` |
| 50 | Número bem formado grande contra número mal formado | `rn012_linha_50_bem_formado_contra_mal_formado` |
