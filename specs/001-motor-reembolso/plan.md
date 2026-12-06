# Plano Técnico — Motor de Cálculo de Reembolso

**Versão:** 1.4 · **Baseado na spec:** 2.0

> **Mudanças da 1.3 para a 1.4 (Desafio 2, D-005 e D-006).** Política por centro de custo vinda de
> arquivo opcional (DT-005 substituída por DT-013); câmbio e conversão no passo 1 (DT-014); opções
> `--politica` e `--cambio` na CLI (DT-007 estendida). Sem os dois arquivos, o comportamento é o
> da spec 1.4: a política v3 continua embutida como instância de `PoliticaDeReembolso`. A política de
> três categorias fixas (seção 4) passa a ser um conjunto de regras por categoria
> (`RegraDeCategoria`: limite ≥ 0 e `Periodicidade` `DIA` ou `DIARIA`); `Categoria` (enum) deixa de
> ser a lista de categorias válidas e vira só o rótulo das três da v3. Pacotes novos: `nucleo`
> (`Periodicidade`, `RegraDeCategoria`, `PoliticaDeReembolso`, `TabelaDeCambio`), `entrada`
> (`LeitorDePolitica`, `LeitorDeCambio`). Nenhuma regra de negócio nasce aqui: ela mora na spec 2.0.

> Aqui mora o COMO. Este arquivo pode e deve falar de linguagem, biblioteca e
> arquitetura. O que ele **não** pode é introduzir regra de negócio nova — se
> apareceu uma, ela pertence à `spec.md`.

---

## 1. Stack

| Escolha | O quê | Por quê | O que descartei e por quê |
|---|---|---|---|
| Linguagem | Java 21 (Amazon Corretto 21.0.12.1) | Escolha do autor; `java` e `javac` 21 já verificados no ambiente. Oferece `record` (dados imutáveis), `sealed interface` e `switch` com padrões, que deixam o modelo curto e checado pelo compilador. | Python, Node e Go seriam viáveis, mas o ambiente Java já está pronto e trocar custaria tempo de configuração sem ganho para as regras. |
| Build | Maven 3.9.11 | Ciclo padrão (`test`, `package`) sem scripts próprios; já instalado. | Gradle: um segundo DSL a aprender e configurar. Scripts manuais: reinventam o ciclo. |
| Testes | JUnit 5 (Jupiter, com testes parametrizados, `@Tag` e `@TempDir`) | `@Tag` permite rodar os testes de uma regra pelo ID; `@TempDir` isola arquivos; parametrização cobre as tabelas de borda da spec. | JUnit 4 e TestNG: sem vantagem aqui. Mockito e AssertJ: o núcleo não tem colaboradores a simular, e as asserções do JUnit bastam. |
| Parsing/validação | **Jackson** (`jackson-databind`): leitura pelos tokens do analisador (`JsonParser`; DT-003 e DT-012, que substituíram o modo árvore) e escrita com `JsonGenerator`. Sem mapeamento automático para classes. | Estrito por padrão (rejeita vírgula sobrando, aspas simples, comentários), o que serve à regra "entrada ilegível gera erro"; lê números decimais como `BigDecimal`; distingue número escrito como inteiro de número com parte decimal; detecta chave repetida; informa linha e coluna do erro; é o padrão de fato no Java, com documentação farta. Ler por tokens deixa classificar o tipo e o tamanho de cada campo sem lançar exceção, necessário para recusar uma despesa inválida sem derrubar o arquivo (RN-012). | Gson: mais simples, mas por padrão aceita formas não padrão de JSON, que teríamos de desligar. `org.json`: a tipagem dos números é menos previsível. Jakarta JSON-P: exige API mais implementação, duas dependências. Parser manual: reinventaria o que já existe. |
| Aritmética monetária | `java.math.BigDecimal`, escala 2, `RoundingMode.HALF_UP`; comparações com `compareTo` | Exata para decimais. É a única forma de cumprir "nenhum centavo difere do cálculo decimal exato" (RN-011) e as fronteiras de 100,00, 100,004, 100,005 e 33,335. | `double` e `float`: não representam 0,1 nem 33,335 exatamente; o arredondamento de fronteira deixaria de ser confiável. `long` em centavos: exigiria converter o texto decimal, multiplicar por 1,5 e arredondar na mão, trocando a biblioteca pela própria implementação. |
| Datas | `java.time` (`LocalDate`, `YearMonth`) | Validação estrita: `2026-02-30` e `2026-13` são recusadas; comparação e ordem prontas. | Texto com expressão regular: aceitaria datas e meses impossíveis. |
| Linha de comando | Leitura manual dos argumentos | Só há um comando (`calcular`) e quatro opções (`--input` e `--output` obrigatórias; `--politica` e `--cambio` opcionais, DT-007). | picocli e commons-cli: uma dependência a mais para três argumentos. |
| Empacotamento | `maven-shade-plugin`: um único jar executável | `java -jar` sem montar classpath; o README fica curto. | `exec:java`: obriga a ter Maven em quem só quer rodar. `jlink` e instaladores: fora do necessário. |

**Fora da stack, de propósito:** Spring Boot, banco de dados, interface gráfica, framework de injeção de dependências, biblioteca de log.

**Nomes confirmados:** pacote base `reembolso`; artefato `motor-reembolso.jar`.

**Versões:** as das bibliotecas e dos plugins serão fixadas na primeira task de configuração do build, usando versões estáveis compatíveis com Java 21. Este plano não as fixa porque não as verifiquei.

**Comandos** (verificados na T-030): `mvn test` roda os testes; `mvn clean verify` (ou `mvn package`) gera `target/motor-reembolso.jar`; `java -jar target/motor-reembolso.jar calcular --input despesas.json --output resultado.json` executa.

## 2. Arquitetura

O sistema é um programa de linha de comando que lê um arquivo, calcula e grava outro. Quatro blocos:

```
CLI ──► Leitor de entrada ──► Núcleo (regras, sem I/O) ──► Escritor de saída
args    JSON → valores brutos    Entrada → ResultadoGeral      ResultadoGeral → JSON
```

| Bloco | O que faz | Depende de |
|---|---|---|
| **CLI** | Lê os argumentos, chama os outros blocos, escolhe o código de saída e escreve mensagens de erro. Não conhece regra. | Leitor, Núcleo, Escritor |
| **Leitor de entrada** | Converte o JSON em uma estrutura de **valores brutos**: cada campo vira "ausente", "nulo", texto, número (`BigDecimal`, com a indicação de que foi escrito como inteiro), booleano ou "outro tipo". Não decide se um valor é válido. Falha se o JSON for ilegível (inclusive número mal formado) ou tiver chave repetida; número bem formado de tamanho extremo **não** é falha: vira "número de tamanho extremo" (D-003). | Jackson |
| **Núcleo** | Todas as regras RN-001 a RN-016: valida, aplica a ordem da seção 8 da spec, calcula e monta o resultado. Só usa a biblioteca padrão do Java. | nada externo |
| **Escritor de saída** | Escreve o `ResultadoGeral` no formato da seção 4.2 da spec, com ordem de campos fixa e dois decimais. | Jackson |

**Fronteiras.** O núcleo não sabe que existe JSON, arquivo ou linha de comando; recebe valores brutos e devolve um resultado. Isso tem duas consequências: (a) a validação da RN-012 (que é regra de negócio) mora no núcleo, e o leitor nunca decide que uma despesa é inválida; (b) qualquer regra pode ser testada sem montar JSON. Trocar o formato de entrada ou de saída mexe só nas bordas. Mudanças de política mexem só no núcleo (seção 4).

**Antes das passagens: validação do arquivo (spec, seção 8, e RN-012).** Falhas aqui produzem um `ErroDeEntrada` (código de saída 1) e **nenhum resultado**. Vêm de duas fontes: o leitor (JSON ilegível, chave repetida em qualquer objeto) e o núcleo (`colaborador.id`, `periodo` válido, `despesas` como lista).

**Dentro do núcleo: três passagens, na ordem da seção 8 da spec.**

| Passagem | Percorre | Executa (passos da spec) |
|---|---|---|
| **A. Elegibilidade** | Cada despesa, na ordem do arquivo, mantendo dois registros em memória: os `id` já vistos e as chaves de duplicata já preservadas | 1 validação (inclui `id` repetido, valor arredondado, **conversão para reais, DT-014**, estorno) → 2 competência, depois categoria → 3 nota fiscal → 4 duplicatas. A primeira etapa que recusa define o motivo e interrompe as seguintes. |
| **B. Viagem** | As despesas que sobreviveram à passagem A, agrupadas por categoria e data | Passo 5, primeira metade: se a condição `em_viagem` diverge dentro de um grupo, todo o grupo é recusado com `VIAGEM_INCONSISTENTE`. Precisa olhar o grupo inteiro antes de qualquer saldo ser consumido. |
| **C. Limite e saldo** | As despesas restantes, na ordem do arquivo | Passo 5, segunda metade (determina o limite normal ou ampliado) e passo 6 (consome o saldo diário nas categorias de periodicidade `dia`, como alimentação, transporte e representação; limita despesa a despesa nas de periodicidade `diaria`, a hospedagem; DT-013). |

O passo 7 (registro) monta um resultado por despesa, na posição original, e calcula os totais. Despesa recusada em qualquer passagem não entra no saldo. Com a lista `despesas` vazia, as passagens não têm o que percorrer: o resultado sai vazio e os totais saem zerados.

## 3. Modelo de dados

Todos os tipos são imutáveis. Valores monetários são sempre `BigDecimal` em escala 2.

**Entrada (produzida pelo leitor, consumida pelo núcleo):**

| Tipo | Campos | Observação |
|---|---|---|
| `Bruto` | Uma de sete variantes: `Ausente`, `Nulo`, `Texto(String)`, `Numero(BigDecimal, escritoComoInteiro)`, `NumeroExtremo`, `Booleano(boolean)`, `Outro` (objeto ou lista) | O núcleo interpreta; o leitor só classifica. `Ausente` (chave inexistente) e `Nulo` (`null` explícito) são distintos porque a spec os trata de forma diferente (RN-012, AMB-021). `escritoComoInteiro` é verdadeiro só para número escrito sem parte decimal nem expoente, e existe para `quantidade_diarias` (RN-003, AMB-004). `NumeroExtremo` é o número bem formado que passa de um limite de tamanho da RN-012 (D-003, AMB-022); não carrega valor, porque criar um `BigDecimal` dele é justamente o risco. Para o núcleo ele é "um número que não pode ser lido": nunca é válido em `valor`, e em `quantidade_diarias` de hospedagem também não. |
| `EntradaBruta` | colaborador.id, periodo.competencia, periodo.inicio, periodo.fim (todos `Bruto`), lista de `DespesaBruta` | Falhas no nível do arquivo viram `ErroDeEntrada` antes de existir `Entrada`. `colaborador.nome` não é lido (informativo). **Desde o plano 1.4**, `colaborador.centro_custo` é lido como valor bruto (`EntradaBruta.centroCusto`) e nunca invalida a entrada; só escolhe a tabela quando há arquivo de política (RN-014, DT-013). |
| `DespesaBruta` | posição (1, 2, ...), `Bruto` para cada campo da seção 4.1 da spec | Item da lista que não é objeto vira uma `DespesaBruta` com todos os campos `Ausente`. |
| `Entrada` | colaboradorId, `Periodo` (inicio, fim, competencia como mês), lista de `DespesaBruta` | Existe só se o arquivo passou na validação de arquivo (RN-012). |

**Dentro do núcleo:**

| Tipo | Campos | Para quê |
|---|---|---|
| `Categoria` | `ALIMENTACAO`, `TRANSPORTE_URBANO`, `HOSPEDAGEM` | **Plano 1.4:** só o rótulo das três categorias da v3 e a normalização do texto; a lista de categorias válidas vem da política (`RegraDeCategoria`, DT-013), como `representacao` e `coworking` (limite 0,00). |
| `Despesa` | posição, id, data (`LocalDate`), categoria (texto em minúsculas), valor (escala 2), temNotaFiscal, emViagem (padrão falso), quantidadeDiarias (padrão 1; lida só em hospedagem), descrição e fornecedor (padrão texto vazio) | Despesa já validada e normalizada (passo 1). |
| `ChaveDeDuplicata` | data, categoria, fornecedor, descrição, valor | Critério da RN-008. Como o valor está sempre em escala 2, a igualdade do `BigDecimal` é segura aqui. |
| `Codigo` | `DADOS_INVALIDOS`, `VALOR_NEGATIVO`, `FORA_DA_COMPETENCIA`, `CATEGORIA_NAO_REEMBOLSAVEL`, `NOTA_FISCAL_AUSENTE`, `DUPLICATA`, `VIAGEM_INCONSISTENTE`, `SALDO_DIARIO_ESGOTADO`, `LIMITE_EXCEDIDO` (e `COMPETENCIA_INCONSISTENTE` e `CENTRO_CUSTO_SEM_POLITICA` para avisos), mais `COTACAO_INDISPONIVEL` (plano 1.4) | Os códigos da seção 4.2 da spec, nada além. |
| `Motivo` | `Codigo`, descrição legível | **É o que carrega a justificativa.** Cada despesa não integral tem exatamente um. |
| `Status` | `APROVADA_INTEGRAL`, `APROVADA_PARCIAL`, `RECUSADA` | Saem como `aprovada_integral`, `aprovada_parcial`, `recusada`. |

**Saída (produzida pelo núcleo, consumida pelo escritor):**

| Tipo | Campos |
|---|---|
| `ResultadoDespesa` | posição, id, data, categoria, valorOriginal, valorAprovado, valorRecusado, status, emViagem, limiteAplicado, lista de `Motivo` (vazia ou com um elemento) e, só em moeda estrangeira, `Cambio` (moeda, valorNaMoeda, taxa, dataCotacao; plano 1.4, DT-014). Os campos que a spec manda sair nulos quando não puderam ser lidos são nulos; `valorAprovado` e `valorRecusado` nunca são nulos. O que é nulo e o que é zero está na tabela "Nulo versus zero" da DT-011. |
| `Aviso` | `Codigo`, descrição |
| `Totais` | quantidade, aprovadas integralmente, parcialmente, recusadas, totalAprovado, totalRecusado, totalEstornosIgnorados |
| `ResultadoGeral` | colaboradorId, `Periodo`, lista de `Aviso`, lista de `ResultadoDespesa` (uma por despesa da entrada, na mesma ordem), `Totais` |

**Estado temporário de uma execução** (não faz parte do resultado): o registro de `id` já vistos (com a posição da primeira ocorrência), o registro de chaves de duplicata preservadas (com o `id` da primeira) e o saldo restante por par (categoria, data). Nascem e morrem dentro de uma execução.

## 4. Como a política é representada

> **Plano 1.4:** esta seção descreve a política v3, que continua embutida (`Politica.v3()`). A política passou a ser lida também de arquivo, por centro de custo (`PoliticaDeReembolso`, DT-013), e os limites da v4 nunca ficam no código.

Os valores da política vivem em **objetos imutáveis (`Politica`, agrupada em `PoliticaDeReembolso`)**, e o motor os recebe como argumento (não é variável global). A política v3 é uma instância criada no código; a v4 é criada a partir do arquivo.

| Parâmetro | Valor | Origem na spec |
|---|---|---|
| Escala monetária e arredondamento | 2 casas, metade para cima | RN-011 |
| Limiar de nota fiscal | 100,00, comparação estritamente maior | RN-005 |
| Fator de viagem | 1,50 | RN-006 |
| Alimentação | limite base 60,00; modo "saldo diário" | RN-001 |
| Transporte urbano | limite base 80,00; modo "saldo diário" | RN-002 |
| Hospedagem | limite base 250,00; modo "por diária", multiplicado por `quantidade_diarias` | RN-003 |

O limite efetivo é calculado (base × fator de viagem quando `em_viagem`; × `quantidade_diarias` em hospedagem), em `BigDecimal`. Os testes confirmam que o resultado coincide com os números explícitos da spec: 90,00, 120,00 e 375,00.

**Custo de mudar a política**, em ordem do mais barato ao mais caro:

1. Mudar um valor (por exemplo, 60 para 70): uma linha no `Politica` e os testes correspondentes.
2. Mudar o fator de viagem ou o limiar de nota: uma linha.
3. Acrescentar uma categoria que use um modo já existente: uma linha na tabela de categorias.
4. Criar um modo de limite novo: um novo componente no passo 6.
5. Mudar a ordem das regras: alterar uma lista, a de etapas da passagem A. Foi a razão para centralizar a ordem em um só lugar (DT-001).

Todas essas mudanças começam pela spec e por uma entrada no `DECISIONS.md`.

## 5. Decisões técnicas

### DT-001 — Três passagens, com a ordem da spec definida em um só lugar

**Contexto:** A seção 8 da spec fixa a ordem das regras, e a ordem muda o resultado (`d-004`, as cópias de `d-004`, `id` repetido). O passo 5 exige olhar todas as despesas do grupo, inclusive as posteriores, antes de qualquer saldo ser consumido.
**Decisão:** O núcleo percorre as despesas em três passagens (seção 2). As etapas 1 a 4 formam uma lista ordenada declarada em um único lugar; cada etapa responde "segue" ou "recusa com este motivo", e a primeira recusa encerra a despesa (AMB-019).
**Alternativa descartada:** Um único laço que aplica todas as regras a cada despesa em sequência. Não consegue verificar a consistência de viagem de um grupo antes de pagar o saldo da primeira despesa do grupo, e espalha a ordem por vários `if`.
**Consequência:** A ordem é legível e testável como lista. A viagem exige uma passagem a mais, mas o custo é desprezível para este tamanho de entrada.

### DT-002 — Núcleo puro; validação como regra de negócio recebendo valores brutos

**Contexto:** A RN-012 é regra de negócio (despesa inválida é recusada sem derrubar as demais). Se o leitor lançasse exceção em campo de tipo errado, o arquivo inteiro cairia.
**Decisão:** O leitor devolve valores brutos classificados e o núcleo decide o que é válido. O núcleo não importa Jackson nem classes de arquivo.
**Alternativa descartada:** Mapear o JSON diretamente para a classe `Despesa`, deixando o Jackson validar tipos. Perderia o controle de quando recusar a despesa, e acoplaria a regra ao formato.
**Consequência:** Os testes do núcleo criam despesas com valores brutos, sem arquivo. O leitor tem pouca lógica e poucos testes. O custo é uma camada de tradução.

### DT-003 — Jackson em modo árvore para ler, `JsonGenerator` para escrever

**Contexto:** Precisamos de leitura estrita, números exatos, detecção de chave repetida e escrita com controle total de ordem de campos e de casas decimais.
**Decisão:** Ler com o `ObjectMapper` configurado para números decimais como `BigDecimal` e para recusar texto depois do JSON; ler como árvore. A detecção estrita de chave repetida do analisador do Jackson fica ligada: chave repetida em qualquer objeto (raiz, `colaborador`, `periodo` ou despesa) torna o arquivo inválido (PD-4, RN-012, código de saída 1). O leitor classifica cada número como escrito como inteiro ou não, conforme o tipo do token (PD-3). Escrever com `JsonGenerator` com `WRITE_BIGDECIMAL_AS_PLAIN`, campo por campo, na ordem da seção 4.2 da spec. Os nomes exatos das opções dependem da versão fixada do Jackson e serão conferidos na primeira task do build.
**Alternativa descartada:** Montar a saída como árvore (`ObjectNode`). Dependendo da versão, a árvore pode remover zeros à direita de `BigDecimal` (60,00 viraria 60), o que quebraria "duas casas decimais". Com o gerador, o texto sai como o `BigDecimal` está.
**Consequência:** O formato da saída fica sob nosso controle e é determinístico (RN-013). Em troca, o escritor é um pouco mais verboso. Um teste confere o texto `60.00`.
**Revisão (D-003, 2026-12-05): a leitura não usa mais `readTree`.** Verificado em Java 21 com o Jackson 2.19.4: o modo árvore impede classificar cada número individualmente. O limite padrão do analisador (1.000 caracteres por número) transforma qualquer número longo em erro de arquivo, e `1E-2147483648` faz a leitura inteira abortar com `NumberFormatException`. O que continua valendo desta DT: Jackson, números como `BigDecimal`, detecção estrita de chave repetida, `JsonGenerator` na escrita. O que muda: o leitor percorre os **tokens** do analisador (`JsonParser`) e monta a própria estrutura interna (mapas e listas de valores já classificados como `Bruto`); ver DT-012.

### DT-004 — `BigDecimal` com escala 2 e `compareTo`; nenhum `double` ou `float` no núcleo

**Contexto:** RN-011 e RN-005 dependem de fronteiras de centavos.
**Decisão:** Todo valor monetário é `BigDecimal` com escala 2, criado a partir do texto do número no JSON. Comparações usam `compareTo`, nunca `equals` (que considera a escala). O arredondamento ocorre uma vez, no passo 1, com `HALF_UP`. Em valores negativos, `HALF_UP` do Java afasta o empate do zero, que é exatamente o que a spec decidiu (PD-6, RN-011: −0,005 vira −0,01).
**Alternativa descartada:** Centavos em `long` (ver seção 1).
**Consequência:** Os casos 33,333, 33,335, 100,004, 100,005 e −0,005 passam por construção. Quem escrever `double` por engano é pego pelos testes de fronteira e pela revisão do diff.

### DT-005 — Política em objeto no código, não em arquivo de configuração

> **SUBSTITUÍDA pela DT-013 (plan 1.4, D-005).** Valeu para as T-001 a T-030.

**Contexto:** Os limites poderiam ficar em um arquivo externo.
**Decisão:** Um objeto `Politica` imutável, injetado no motor (seção 4).
**Alternativa descartada:** Arquivo de configuração (JSON ou propriedades). Acrescentaria leitura, validação do próprio arquivo e um segundo formato de erro, para uma política que muda por decisão registrada na spec (e portanto por commit), não por operação.
**Consequência:** Mudar um limite é uma alteração de código com teste. Quem não programa não muda a política, e isso é intencional.

### DT-006 — Saída determinística e gravada só em caso de sucesso

**Contexto:** RN-013 exige que a mesma entrada produza a mesma saída; RN-012 exige "nenhum resultado" quando o arquivo é inválido.
**Decisão:** O resultado inteiro é construído em memória e serializado em bytes antes de qualquer gravação. Só então o arquivo de saída é criado ou sobrescrito, em UTF-8. A ordem dos campos é a da seção 4.2; a lista de resultados mantém a ordem da entrada; nenhuma estrutura de ordem indefinida (como um mapa sem ordem) é percorrida para escrever.
**Alternativa descartada:** Escrever enquanto calcula. Um erro no meio deixaria um arquivo parcial.
**Consequência:** Não há saída parcial. Toda a execução cabe em memória, o que é irrelevante para este problema.

### DT-007 — Linha de comando manual e códigos de saída

**Contexto:** A spec exige "erro legível e nenhum resultado" para entrada inválida, mas não define como a linha de comando sinaliza.
**Decisão:** A classe da CLI é chamada por `main` e devolve um inteiro, para ser testada sem iniciar outra JVM. Códigos, confirmados pelo autor: **0** sucesso (inclusive com despesas recusadas e com lista de despesas vazia, que são resultado, não erro); **1** entrada inválida (arquivo de entrada inexistente, ilegível ou inválido no nível do arquivo, inclusive chave repetida e período inválido; mensagem em `stderr`, nenhum arquivo de saída criado); **2** uso incorreto (argumento faltando, desconhecido ou repetido, comando diferente de `calcular`, ou `--output` igual a `--input` para a entrada nunca ser sobrescrita; mensagem de uso em `stderr`, nada tocado em disco); **3** erro de gravação da saída ou erro interno inesperado.
**Alternativa descartada:** Usar picocli (ver seção 1).
**Consequência:** Os cenários de erro viram testes simples de integração da CLI. Os códigos são decisão técnica do plano, não da spec.

**Extensão (plan 1.4, D-005 e D-006):** `calcular --input <f> --output <f> [--politica <f>] [--cambio <f>]`, opções em qualquer ordem, cada uma uma vez. Arquivo de política ou de câmbio inexistente, ilegível ou inválido → código 1, mensagem em `stderr`, nada gravado, antes de examinar qualquer despesa. `--output` igual a `--input`, `--politica` ou `--cambio` → código 2. Sem `--politica` vale a v3 embutida; sem `--cambio`, só BRL converte.

### DT-013 — Política externa por centro de custo (substitui a DT-005)

**Contexto:** a spec 2.0 (seção 4.3, RN-014, RN-016) exige política por centro de custo vinda de arquivo, categorias novas e categorias não reembolsáveis, sem limite fixo no código.
**Decisão:** `PoliticaDeReembolso` guarda a política `padrao` e um mapa (ordenado) centro → `Politica`; cada `Politica` guarda fator, limiar e um mapa categoria → `RegraDeCategoria(limite, periodicidade)`. A categoria não declarada num centro herda a do padrão. Centro ausente ou desconhecido usa o padrão. Limite 0,00 = não reembolsável (passo 2). `LeitorDePolitica` lê por tokens do Jackson (chave repetida, `BigDecimal` pelo texto, tamanho extremo como na DT-012) e entrega a `PoliticaDeReembolso`. A política v3 é `PoliticaDeReembolso.v3()`; os construtores e métodos antigos de `Politica` continuam existindo para os testes do Desafio 1.
**Alternativa descartada:** manter o enum de categorias e acrescentar `representacao` nele (limite continuaria no código).
**Consequência:** mudar um limite é mudar o arquivo; categoria nova não toca o código.

### DT-014 — Câmbio e conversão no passo 1

**Contexto:** RN-015 e AMB-029 a AMB-035.
**Decisão:** `TabelaDeCambio` (moeda → mapa ordenado data → taxa) devolve a cotação da data ou a mais recente anterior da própria moeda. A conversão usa `BigDecimal`: `valor_na_moeda` arredondado a 2 casas (HALF_UP), × taxa, arredondado a 2 casas (HALF_UP). O `Processador` recebe a tabela; o núcleo continua sem I/O. O leitor de câmbio tem as mesmas garantias do de política.
**Alternativa descartada:** converter na CLI ou no leitor (a regra teria de existir fora do núcleo).
**Consequência:** nota fiscal, estorno, duplicata, limites, saldos e totais já trabalham em reais, sem mudança além do passo 1.

### DT-008 — Empacotamento em jar único

**Contexto:** O README precisa permitir rodar "sem intervenção" (rubrica).
**Decisão:** `mvn package` gera um jar com as dependências embutidas (`maven-shade-plugin`), com a classe `main` no manifesto.
**Alternativa descartada:** `exec:java` (ver seção 1).
**Consequência:** Quem tem só o Java roda o jar. O jar fica maior que o necessário, o que não importa aqui.

### DT-009 — Rastreabilidade por `@Tag` e resultado esperado escrito à mão

**Contexto:** A rubrica pede cadeia spec → task → commit → teste, e a spec (seção 9) exige um teste por regra citando o ID.
**Decisão:** (a) Cada teste de regra leva `@Tag("RN-0NN")`, e `@Tag("AMB-0NN")` quando cobre uma ambiguidade; (b) o resultado esperado do exemplo oficial é escrito à mão a partir da tabela 7.1 da spec, nunca gerado pelo programa.
**Alternativa descartada:** Gerar o arquivo esperado rodando o programa: o teste passaria sempre, até com a regra errada. Testes automáticos que verificam a existência das tags e a pureza do núcleo (testes de guarda arquitetural) ficaram **fora do escopo inicial**, por decisão do autor; podem ser reavaliados mais tarde.
**Consequência:** A conferência de que cada regra tem teste é feita pela matriz de cobertura do `tasks.md` e pela execução por tag (`mvn test -Dgroups=RN-005`), não por um teste automático. Fica a cargo da revisão ao fechar cada fase.

### DT-010 — Textos de descrição centralizados; testes conferem o código

**Contexto:** A spec define os códigos e dá exemplos de descrição, mas as descrições não são o contrato (a spec exige, para alguns, que citem um `id` ou uma posição).
**Decisão:** As descrições nascem de modelos de texto em um único lugar. Os testes afirmam sobre `Codigo` e, quando a spec exige, sobre a presença do `id` ou da posição citados; não comparam o texto inteiro.
**Alternativa descartada:** Comparar a descrição exata em todos os testes: qualquer ajuste de redação quebraria dezenas de testes sem mudar regra.
**Consequência:** A redação pode ser melhorada sem retrabalho. Fica sem teste a qualidade do texto, o que é aceitável.

### DT-011 — Como o plano implementa as decisões de borda da spec 1.2

**Contexto:** A spec 1.2 (`D-002`) decidiu os sete comportamentos que a versão anterior deste plano deixara pendentes (PD-1 a PD-7) e o autor confirmou quatro interpretações complementares em 2026-12-04. Esta DT mapeia cada decisão para a implementação e lista os detalhes puramente técnicos. Ela **não cria regra**: cada linha cita a seção da spec que a determina.
**Decisão:** Seguir as tabelas A, B e C abaixo. Não há item pendente de decisão.
**Alternativa descartada:** Manter comportamentos provisórios no plano: a spec já decidiu, e o plano deve apenas segui-la.
**Consequência:** As tasks de leitor, validação e saída podem ser escritas sem bloqueio. Qualquer ajuste de comportamento volta pela spec e pelo `DECISIONS.md`.

#### A. Detalhes puramente técnicos (não mudam nenhuma saída observável; não precisam da spec)

| Item | Escolha |
|---|---|
| Normalização da categoria | Calculada já no passo 1 como valor derivado, só para a RN-012 saber se a despesa é hospedagem (validação de `quantidade_diarias`); a recusa por categoria continua no passo 2. Usa `Locale.ROOT`, para não depender do idioma do computador. Resolve a pequena tensão entre RN-012 e a seção 8 sem mudar nenhum resultado. |
| Ordem entre `id` repetido e os demais campos inválidos | Primeiro o `id`, depois os demais campos, depois o valor (como diz a seção 8, passo 1). Entre `id` repetido e outro campo inválido só muda a redação da descrição; o código é `DADOS_INVALIDOS` nos dois casos. |
| Chave de duplicata | Valor em escala 2, para a igualdade do `BigDecimal` ser segura. |
| Codificação e gravação | UTF-8 explícito na leitura e na escrita; saída só gravada em sucesso; arquivo existente é sobrescrito; diretório da saída que não existe não é criado (erro, código 3). |
| Número JSON bem formado muito grande ou de expoente extremo | **Substituída pela D-003 (spec 1.3, AMB-022).** Não há mais erro de arquivo por tamanho de número: ele é classificado individualmente como `NumeroExtremo` (DT-012). |
| `quantidade_diarias` sem teto | Inteiro de qualquer tamanho até os limites de 1.000 dígitos da D-003 (AMB-022), multiplicado em `BigDecimal`; acima disso, `NumeroExtremo`, que invalida a despesa em hospedagem. (Na prática já havia um teto de 1.000 caracteres, por causa do limite padrão do Jackson.) |
| Exceção inesperada | Capturada na CLI: código 3 e mensagem, sem pilha de chamadas para o usuário. |
| Descrições dos motivos | Modelos centralizados (DT-010). |
| Mês de `competencia` | Leitura estrita no formato `AAAA-MM` (dois dígitos para o mês); `2026-7` não é aceito. |

#### B. Decisões da spec 1.2 e como o plano as implementa

| Decisão | Spec | Implementação no plano |
|---|---|---|
| **PD-1** `valor` ilegível (ausente, `null` ou não numérico) | RN-012, 4.2, AMB-020 | O núcleo gera resultado com `valorOriginal` nulo, `valorAprovado` 0,00, `valorRecusado` 0,00 e motivo `DADOS_INVALIDOS`. Os totais não somam nada dessa despesa; ela conta em `recusadas`. |
| **PD-2** campos opcionais | 4.1, RN-012, AMB-021 | O leitor preserva `Ausente`, `Nulo` e o tipo. O núcleo: `Ausente` usa o padrão; qualquer outro valor que não seja do tipo certo (inclusive `Nulo`) torna a despesa `DADOS_INVALIDOS` em `descricao`, `fornecedor` e `em_viagem`. |
| **PD-3** `quantidade_diarias` | RN-003, RN-012, AMB-004 | Aceita só `Numero` com `escritoComoInteiro` verdadeiro e valor maior que zero. `2.0`, `2e0`, `"2"`, `true` e `null` são inválidos em hospedagem. |
| **PD-4** chave repetida | RN-012, AMB-018 | O leitor liga a detecção estrita de chave repetida (DT-003): erro de arquivo, código 1, sem resultado. |
| **PD-5** `competencia` | 4.1, RN-007, RN-012, AMB-010 | Validação de arquivo no núcleo: `competencia` deve ser `Texto` no formato `AAAA-MM` com mês de 01 a 12; ausente, de outro tipo ou mês inexistente é erro de entrada (código 1). Se for válida e divergir de `inicio`/`fim`, gera o aviso `COMPETENCIA_INCONSISTENTE` e o cálculo segue. |
| **PD-6** empate negativo | RN-011, AMB-014 | `HALF_UP` do Java (DT-004). |
| **PD-7** lista vazia | RN-012, RN-013, 4.2, AMB-018 | A lista `despesas` precisa existir como lista (ausente, `null` ou outro tipo é erro de arquivo); vazia é válida. As passagens não percorrem nada; `resultados` sai vazia, contagens 0 e totais 0,00 (incluindo `total_estornos_ignorados`). |
| **Confirmação 1** | RN-003, RN-012, AMB-004, D-002 | `quantidade_diarias` só é lida e validada quando a categoria normalizada é `hospedagem`; nas demais, o campo é ignorado, inclusive com `null` ou `2.0`. |
| **Confirmação 2** | 4.1, AMB-021, D-002 | `colaborador.nome` e `colaborador.centro_custo` não são lidos nem validados. |
| **Confirmação 3** | RN-012, D-002 | `periodo.inicio` e `periodo.fim` precisam ser datas válidas; `inicio` igual a `fim` é válido; `inicio` posterior a `fim` é erro de entrada (código 1). |
| **Confirmação 4** | RN-011, RN-012, D-002 | O zero é testado depois do arredondamento: 0,004 e −0,004 viram 0,00 e a despesa é `DADOS_INVALIDOS`. |
| **D-003** número de tamanho extremo | RN-012, AMB-022, 4.1, 4.2 | O leitor classifica o número pelo texto antes de criar qualquer `BigDecimal` e entrega `NumeroExtremo` (DT-012). No núcleo, `valor` que não é `Numero` é `DADOS_INVALIDOS` com `valorOriginal` nulo; o arredondamento nunca recebe um número fora dos limites. `NumeroExtremo` negativo não é estorno (não passa pelo passo de estorno) e não entra em `total_estornos_ignorados`. |

Aplicações literais da spec, sem nada a decidir:

| Caso | Comportamento | Fonte na spec |
|---|---|---|
| Item de `despesas` que não é um objeto | Despesa com todos os campos obrigatórios ausentes: `DADOS_INVALIDOS`; mantém sua entrada no resultado; campos não lidos nulos | RN-012, RN-013 |
| Tipo errado em `id`, `data`, `categoria`, `valor`, `tem_nota_fiscal`, `em_viagem`, ou `quantidade_diarias` em hospedagem | `DADOS_INVALIDOS` | Seção 8, passo 1 ("campos e tipos válidos"); RN-012 |
| `id` que não é texto | Despesa inválida; não há identificador a reservar | RN-012; seção 8, passo 1 |
| Despesa inválida com `valor` legível e positivo | `valor_aprovado` 0,00; `valor_recusado` igual ao `valor_original` | RN-004 (aprovado + recusado = original para valor positivo) |
| Despesa inválida com `valor` legível, zero ou negativo | `valor_recusado` 0,00; não entra em `total_estornos_ignorados` (só `VALOR_NEGATIVO` entra) | Seção 4.2 (`valor_recusado`, `total_estornos_ignorados`) |
| Estorno | `valor_aprovado` e `valor_recusado` 0,00 | RN-010 |
| `limite_aplicado` | Nulo em toda recusa dos passos 1 a 4 e em `VIAGEM_INCONSISTENTE` (o grupo é recusado antes de o limite ser determinado) | Seção 4.2; seção 8, passo 5 |

**Nulo versus zero na saída** (como a spec 1.2 define):

| Campo | Nulo significa | Zero significa |
|---|---|---|
| `valor_original` | O `valor` não pôde ser lido (ausente, `null`, tipo errado, número de tamanho extremo, item que não é objeto) | O `valor` foi lido e vale 0,00 depois de arredondar (despesa inválida) |
| `valor_aprovado` | Nunca é nulo | Nada será reembolsado (inclusive quando o `valor` não pôde ser lido) |
| `valor_recusado` | Nunca é nulo | Nada foi recusado: despesa integral, estorno, despesa inválida com valor não positivo, ou `valor` não lido |
| `limite_aplicado` | O limite não foi determinado | Não se aplica: nenhum limite vale 0,00 |
| `em_viagem` | O campo da despesa não pôde ser lido (tipo errado ou item que não é objeto) | Não se aplica: `false` significa "declarado falso ou ausente", e é diferente de nulo |
| `total_estornos_ignorados` | Nunca é nulo | Não há estornos ignorados |

#### C. Esclarecimentos já decididos na spec 1.2 (sem decisão nova)

Duas observações de consistência surgiram na revisão do plano e foram resolvidas na spec 1.2 (complemento da D-002 em `DECISIONS.md`, 2026-12-04). O plano apenas as segue.

1. **`quantidade_diarias` só em hospedagem.** Seções 4.1 e 9 da spec, RN-003, RN-012, AMB-004 e AMB-021: o campo só é lido e validado em despesa de hospedagem; nas demais categorias é ignorado, inclusive `null` e `2.0`. Implementação: ver a confirmação 1 na tabela B.
2. **Estrutura de entrada.** Seção 4.1 e RN-012 da spec: `colaborador` e `periodo` devem ser objetos JSON, e `colaborador.id` é obrigatório e deve ser texto. Ausência, `null` ou tipo incorreto de `colaborador.id`, e `colaborador` ou `periodo` que não sejam objetos, são erro de arquivo (validação de arquivo no núcleo, antes das passagens; `ErroDeEntrada`, código de saída 1, sem resultado).

### DT-012 — Leitura por tokens e classificação do tamanho dos números (D-003)

**Contexto:** A D-003 (spec 1.3, AMB-022) manda recusar só a despesa quando um número bem formado passa de três limites de tamanho, sem derrubar o arquivo, antes de qualquer arredondamento. Verificado em Java 21, Jackson 2.19.4: com `readTree`, (a) o limite padrão de 1.000 caracteres por número aborta a leitura inteira para um número longo, e (b) `1E-2147483648` aborta a leitura com `NumberFormatException`; os dois impedem classificar o número individualmente. O arredondamento de `1E999999999` lança `ArithmeticException`, e `1E10000000` leva 5,5 s.
**Decisão:** O leitor deixa de usar `readTree` e percorre os tokens do `JsonParser`, montando uma estrutura interna de mapas (ordem de inserção) e listas cujas folhas já são `Bruto`. Para cada token numérico lê só o **texto** (`getText()`), nunca `getNumberValue` nem `getDecimalValue`, e classifica nesta ordem, parando no primeiro limite excedido:
1. dígitos do coeficiente (os da mantissa, sem sinal nem ponto) > 1.000;
2. expoente escrito fora de −1.000 a +1.000 (expoente com mais de quatro dígitos depois de tirar zeros à esquerda já está fora, sem converter);
3. só então cria o `BigDecimal` a partir do texto (agora barato e seguro: no máximo 1.000 dígitos e expoente limitado) e confere se a parte inteira tem mais de 1.000 dígitos (precisão menos escala; o valor zero nunca excede).
Se excedeu, a folha é `NumeroExtremo`; senão, `Numero(valor, escritoComoInteiro)`, com `escritoComoInteiro` verdadeiro quando o token é inteiro. O limite padrão do Jackson para o tamanho do texto de um número é elevado ao máximo (a proteção passa a ser esta classificação, que custa tempo linear no tamanho do texto); o texto já está inteiro em memória. Os três limites ficam em um só lugar, em constantes. Mantidos: detecção estrita de chave repetida (ligada na fábrica do analisador), UTF-8 estrito, BOM, texto depois do JSON (verificado à mão: `nextToken()` depois da raiz não pode devolver token) e arquivo vazio. Número mal formado continua sendo erro do analisador (arquivo ilegível, código 1). A mensagem de erro por limite de profundidade ou de tamanho de texto do Jackson deixa de falar de "número".
**Alternativa descartada:** (1) Capturar `NumberFormatException` e `ArithmeticException` em volta do `readTree` e do arredondamento: a leitura inteira já abortou, então não há como seguir com as demais despesas, e a faixa lenta (`1E10000000`) passaria. (2) Subclassificar `BigDecimal` ou embrulhar o analisador para marcar números dentro da árvore: truque frágil. (3) Estimar o limite pelo `BigDecimal` pronto: não funciona para `1E-2147483648`, que nem chega a existir.
**Consequência:** Um ajuste interno do leitor (T-006, com rastreabilidade em T-011); a arquitetura (leitor → valores brutos → núcleo → escritor) e as fronteiras de pacote não mudam. O núcleo recebe uma variante nova (`NumeroExtremo`) e não importa Jackson. A estrutura de testes do leitor muda onde os testes da T-006 afirmavam "número com mais de 1.000 caracteres é erro de arquivo".

## 6. Estratégia de testes

- **Nível:** Aproximadamente 75% unitários sobre o núcleo (regras, sem JSON, com despesas montadas a partir de valores brutos); 15% de integração (leitor e escritor, e leitor + núcleo + escritor sobre trechos de JSON); 10% de integração da CLI de ponta a ponta, chamando a classe da CLI em processo com arquivos temporários (`@TempDir`). Os testes de unidade rodam em milissegundos; os da CLI cobrem o exemplo oficial, os códigos de saída e a ausência de saída em erro.
- **Cada `RN-NNN` da spec tem teste?** Uma classe de teste por regra, com `@Tag("RN-0NN")`; cada critério de aceite listado na regra (seção 5 da spec) vira pelo menos um teste. A garantia de que nenhuma regra ficou sem teste vem da matriz de cobertura do `tasks.md`, conferida ao fechar cada fase, e da execução por tag (`mvn test -Dgroups=RN-005` deve rodar e passar). Não há teste automático que verifique a existência das tags (DT-009).
- **Casos de borda da seção 7 da spec:** As 14 linhas da tabela 7.1 são cobertas em duas camadas: um teste de ponta a ponta com o arquivo `exemplos/despesas-exemplo.json` (lido do repositório, sem cópia) contra um resultado esperado **escrito à mão** em `src/test/resources`, e testes unitários por despesa. Cada linha da tabela 7.2 vira um teste, parametrizado quando as linhas diferem só nos dados, com o rótulo da linha no nome. O resultado esperado é comparado por valor (números com `compareTo`), e um teste à parte confere o texto `60.00` e `0.00` na saída.
- **Decisões PD-1 a PD-7 e confirmações (DT-011, tabela B):** cada decisão tem pelo menos um teste na classe da regra que a spec indica, com `@Tag("AMB-020")` ou `@Tag("AMB-021")` quando aplicável. Os casos vêm dos critérios de aceite da RN-003, RN-006, RN-007, RN-011, RN-012 e RN-013 e das 11 linhas novas da tabela 7.2.
- **D-003 (DT-012):** testes no leitor (`LeitorDeEntradaTest`) para a classificação pelo texto: `1E999999999`, `-1E999999999`, `1E-999999999`, `1E-2147483648`; coeficiente de 1.000 e de 1.001 dígitos; expoente −1000, +1000, −1001 e +1001; parte inteira de 1.000 e de 1.001 dígitos (`1E999`, `1E1000`, `0.001E1000`); número comum intacto (`60.00`, `2`, `2.0`); número mal formado (`1E`, `1.`, `.5`, `01`, `+1`) ainda é erro de arquivo; tempo curto para um número de milhões de dígitos. Testes no núcleo e de ponta a ponta (`Rn012...`, `@Tag("AMB-022")`): `valor_original` nulo, arquivo com despesa extrema e despesa válida, `quantidade_diarias` extrema.
- **Nomenclatura:** Classes `Rn0NN<Tema>Test` (por exemplo, `Rn005NotaFiscalTest`); métodos `rn005_d004_100_01_sem_nota_recusa_integral`, que começam pelo ID da regra e citam o caso da spec (`d-004`, `7.2-copias-d004`). `@DisplayName` repete o ID e o caso em português. `@Tag` com o ID da regra e, quando aplicável, o da ambiguidade, permitindo `mvn test -Dgroups=RN-005`.

**Cobertura por regra** (casos que a spec lista; todos obrigatórios):

| Regra | Classe | Casos |
|---|---|---|
| RN-001 | `Rn001AlimentacaoSaldoDiarioTest` | `d-001` + `d-002` (60,00 e 0,00); ordem trocada (38,00 e 22,00); `d-006` com saldo restante 5,10; dia seguinte sem acúmulo; 60,00 e 60,01 |
| RN-002 | `Rn002TransporteSaldoDiarioTest` | `d-003` recebe 80,00; 50 + 50 (50 e 30); saldos de alimentação e transporte independentes |
| RN-003 | `Rn003HospedagemPorDiariaTest` | `d-010` sem campo (250,00 e 230,00); com `2` (480,00); `2.0` (`DADOS_INVALIDOS`); 800,00 com 3 diárias (750,00); quantidade 0, negativa, 1,5, `2e0`, texto `"2"`, booleano e `null` em hospedagem (`DADOS_INVALIDOS`); em alimentação, `5`, `2.0` e `null` ignorados; descrição nunca lida |
| RN-004 | `Rn004ReembolsoParcialTest` | `d-014` (60,00 e 1,00); `d-002` (`recusada` por saldo); propriedade `aprovado + recusado = original` sobre o exemplo |
| RN-005 | `Rn005NotaFiscalTest` | `d-003`, `d-004`, `d-013`, `d-010`; 100,004 e 100,005; 110,00 sem nota em viagem; nota avaliada sobre o valor arredondado, antes do limite |
| RN-006 | `Rn006ViagemTest` | `d-014` com e sem o campo; `d-001` + `d-002` em viagem (72,50 e 17,50); conflito (ambas recusadas); `d-003`/`d-004` em viagem; hospedagem 375,00 e 750,00; `d-011` sem inferir viagem; `em_viagem` ausente, `null`, texto e número; despesa recusada antes do passo 5 fora do grupo; conflito detectado também quando a divergente está depois no arquivo |
| RN-007 | `Rn007CompetenciaTest` | `d-008`; 30/06, 01/07, 31/07, 01/08; aviso com `fim` em agosto; período parcial sem aviso; `inicio` igual a `fim` |
| RN-008 | `Rn008DuplicatasTest` | `d-006` + `d-007`; terceira despesa de 10,00 recebe 5,10; três ocorrências; fornecedor diferente e valor 54,91; as duas cópias de `d-004` nas duas ordens |
| RN-009 | `Rn009CategoriasTest` | `d-005`; `d-014`; `alimentação` e `alimentacao ` recusadas; `Alimentacao` aceita |
| RN-010 | `Rn010EstornosTest` | `d-009` (0,00, 0,00, total −45,00); despesa de 50,00 no mesmo dia sem abatimento |
| RN-011 | `Rn011ArredondamentoTest` | 33,333; 33,335; 33,3349; 0,005; 0,004; 100,004; 100,005; −0,005 (vira −0,01, `VALOR_NEGATIVO`, total −0,01); −45,005; ±0,004 (`DADOS_INVALIDOS`); os mesmos valores lidos do JSON, para provar que o leitor não passa por `double` |
| RN-012 | `Rn012ValidacaoDaEntradaTest` | `valor` sem leitura (ausente, `null`, texto) com 0,00 em aprovado e recusado e totais sem contribuição; valor zero; `id` repetido em três variantes (conteúdo diferente, idêntico, três ocorrências); primeira ocorrência recusada por outro motivo; `id` repetido não consome saldo; `descricao`, `fornecedor` e `em_viagem` ausentes, `null` e de tipo errado; `inicio` posterior a `fim` e `inicio` igual a `fim`; `competencia` ausente, `null`, número, `2026-7`, `2026-13`, `2026-00` e `julho de 2026`; datas de período inválidas; `despesas` ausente, `null` ou não lista; lista vazia; item de `despesas` que não é objeto; `colaborador.id` ausente, `null` e numérico (`417`); `colaborador` e `periodo` ausentes, `null` ou que não sejam objetos (texto, lista); `colaborador.nome` e `colaborador.centro_custo` de qualquer tipo sem efeito |
| RN-013 | `Rn013IntegridadeDoResultadoTest` | Mesma quantidade e ordem de resultados; `status` integral se e só se sem motivo; um motivo nos demais; contagens somam o total; somas dos totais; duas execuções idênticas; exemplo oficial com 14 resultados (3 + 4 + 7); lista vazia com totais zerados |
| RN-014 (plano 1.4) | `PoliticaDeReembolsoTest`, `LeitorDePoliticaTest`, `Rn014PoliticaPorCentroDeCustoTest`, `Rn014ArquivoRealDoEnvelopeTest` | Tabela do centro; centro desconhecido, ausente, `null`, vazio, de outro tipo e de outra caixa usam o padrão com aviso; categoria não declarada cai no padrão; limite 0,00 não reembolsável; arquivo de política inválido; v4 real do envelope |
| RN-015 (plano 1.4) | `TabelaDeCambioTest`, `LeitorDeCambioTest`, `Rn015MoedaEConversaoTest`, `Rn015MoedaBordasTest`, `EscritorDeSaidaCambioTest` | Moeda ausente, `BRL`, minúscula e inválida; cotação da data, sábado, antes e depois do arquivo; sem cotação; dois arredondamentos; converte para zero; estorno com e sem cotação; nota, duplicata, limite e saldo em reais; ordem após a conversão; campos de câmbio na saída |
| RN-016 (plano 1.4) | `Rn016RepresentacaoTest` | Limite 300,00/450,00 do centro, saldo diário, viagem, não reembolsável fora do centro |
| Aceite do envelope (plano 1.4) | `CliEnvelopeTest`, `EnvelopeV4Test` | Opções `--politica` e `--cambio`; tabelas 7.3.1 a 7.3.3 com resultados escritos à mão em `src/test/resources` |

**Testes transversais** (além das regras):

- **`OrdemDasRegrasSecao8Test`:** `id` antes de duplicata; nota antes de duplicata; nota antes de limite; recusadas não consomem saldo; viagem verificada no grupo inteiro antes do saldo; primeiro impedimento define o motivo (despesa fora do período e sem nota); validação do arquivo antes do passo 1.
- **`PoliticaTest`:** 60,00, 80,00, 250,00, fator 1,50 (resultando em 90,00, 120,00, 375,00) e limiar 100,00.
- **`LeitorDeEntradaTest` e `EscritorDeSaidaTest`:** classificação de tipos (`Ausente` contra `Nulo`); número escrito como inteiro contra `2.0`, `2e0` e `1E2`; JSON malformado; texto depois do JSON; chave repetida na raiz, em `colaborador`, em `periodo` e em uma despesa; `colaborador.nome` com qualquer tipo, sem efeito, e `colaborador.centro_custo` de qualquer tipo entregue bruto e sem invalidar a entrada (plano 1.4; só tem efeito com arquivo de política); ordem dos campos; duas casas decimais; `null`; acentos em UTF-8.
- **`CliTest` (integração da CLI):** sucesso; lista de despesas vazia (código 0 e saída gravada); argumento faltando (2); arquivo inexistente (1); entrada inválida sem saída criada (1), incluindo chave repetida e `competencia` inválida; diretório de saída inexistente (3); saída sobrescrita.
- **Propriedades sobre o exemplo oficial:** `aprovado + recusado = original` e soma dos positivos 1861,84 = 585,43 + 1276,41.

**Dados de teste:** montados por funções auxiliares (despesa-padrão com campos substituíveis); o exemplo oficial é lido do arquivo do repositório.

## 7. Riscos

| Risco | Probabilidade | Prevenção | O que faço se acontecer |
|---|---|---|---|
| Erro de arredondamento por uso de `double` (inclusive via leitor do JSON) | Média | `BigDecimal` desde o texto; configuração do Jackson para decimais; teste de 33,335 e 100,005 lidos do JSON; revisão do diff | Corrigir na origem e acrescentar o caso que falhou à RN-011 |
| `BigDecimal` com escalas diferentes se comparando mal (100,0 contra 100,00) | Média | Tudo em escala 2 após o passo 1; `compareTo` nas comparações; chave de duplicata em escala 2; testes com `100.0`, `100` e `1e2` na entrada | Corrigir a comparação e acrescentar o teste |
| Saída sem os dois decimais (60 em vez de 60.00) por normalização da árvore do Jackson | Média | Escrita com `JsonGenerator` e `WRITE_BIGDECIMAL_AS_PLAIN`; teste de texto da saída | Trocar para escrita de texto numérico explícito |
| Ordem das regras implementada errada, em especial nota antes de duplicata e `id` antes de tudo | Média | Lista de etapas em um só lugar (DT-001); `OrdemDasRegrasSecao8Test` com os casos de `d-004` e do `id` | A spec manda: o código é o bug. Corrigir o código e o teste. |
| Verificação de viagem feita sem olhar o grupo inteiro (só as despesas já vistas) | Média | Passagem B separada (DT-001); teste com a divergente depois no arquivo | Corrigir a passagem e acrescentar o caso à RN-006 |
| Leitor perder a distinção entre ausente, `null`, tipo errado e número escrito como inteiro | Média | `Bruto` com `Ausente`, `Nulo` e `escritoComoInteiro` (seção 3); testes do leitor para `2`, `2.0`, `2e0` e `null` | Corrigir o leitor e acrescentar o caso à RN-012 ou à RN-003 |
| Chave repetida ou JSON fora do padrão aceitos em silêncio pelo Jackson | Baixa | Configuração estrita e detecção de chave repetida ligada (DT-003); testes no leitor e na CLI | Ajustar a configuração; conferir o nome da opção na versão fixada |
| Código divergir das decisões da D-002 (PD-1 a PD-7) | Média | Tabela B da DT-011 com um teste por decisão; revisão do diff contra a spec | Parar, corrigir o código ou, se a spec estiver errada, a spec primeiro, e registrar no `DECISIONS.md` |
| Normalização de categoria por caixa depender do idioma do computador (o `I` maiúsculo em turco) | Baixa | `Locale.ROOT` | Teste com a localidade trocada |
| Acentos corrompidos no Windows por codificação padrão | Média | Leitura e escrita sempre com UTF-8 explícito; teste com acentos nas descrições | Corrigir o ponto que usou a codificação padrão |
| Casos ocultos com entradas inesperadas (tipos trocados, campos nulos, números enormes) causando exceção não tratada | Média | Despesa inválida nunca lança exceção (valores brutos, DT-002); captura final na CLI com código 3 e mensagem; testes de tipos trocados; **números enormes: caso materializado e decidido na D-003 (AMB-022) e tratado na DT-012** | Transformar o caso em teste, decidir o comportamento na spec e registrar (feito para números enormes) |
| Regra de negócio surgir só no código ou no chat | Média | `CLAUDE.md` e DT-011 tornam explícito; parar e corrigir a spec antes de seguir | Registrar no `DECISIONS.md`, corrigir a spec e depois o código |
| Mudança de requisito do Dia 2 exigir mexer em várias partes | Média | Política em um objeto (seção 4), ordem em uma lista, regras em componentes pequenos, sem generalizar antes da hora | Spec, `DECISIONS.md`, tasks e código, nessa ordem; medir arquivos tocados para o relatório |
| Teste esperado gerado pelo próprio programa (passa sempre) | Baixa | Resultado esperado escrito à mão a partir da spec (DT-009) | Reescrever o esperado e rever os testes que dependiam dele |
| Regra sem teste passar despercebida (sem teste automático de guarda) | Média | Matriz de cobertura do `tasks.md` conferida ao fechar cada fase; execução por `@Tag` (DT-009) | Acrescentar o teste que faltou e registrar no relatório |
| Build ou jar executável falhar na máquina de quem corrige | Baixa | Primeira task cria o build; `mvn package` e `java -jar` verificados pelo README; versões fixadas | Corrigir o `pom.xml` e o README e voltar a verificar |
| Caminho do projeto com espaços (`Anthropic Academy`) quebrar scripts ou testes | Baixa | Nenhum script próprio; caminhos tratados como objetos de caminho, nunca concatenados; teste de CLI com diretório temporário com espaço no nome | Corrigir o ponto que concatenou texto |
