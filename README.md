# Motor de reembolso de despesas corporativas

CLI em Java que lê um JSON de despesas de um colaborador e grava um JSON com o valor reembolsável e
a justificativa de cada despesa. Projeto do **Desafio Prático de SDD** (Spec Driven Development): o
que o sistema faz está na spec, e o código segue a spec, não o contrário.

> O enunciado do desafio, a rubrica e o FAQ continuam no repositório:
> [`DESAFIO.md`](DESAFIO.md), [`RUBRICA.md`](RUBRICA.md) e [`FAQ.md`](FAQ.md).

## Requisitos

- **Java 21** (JDK). Confirme com `java -version`.
- **Maven 3.9.x**, rodando com o JDK 21. Confirme com `mvn -v` (a linha *Java version* deve ser 21).

Se o seu `JAVA_HOME` aponta para outra versão, aponte-o para um JDK 21 só na sessão do terminal
antes de rodar o Maven (por exemplo, `export JAVA_HOME=/caminho/do/jdk-21` no Git Bash).

## Compilar, testar e gerar o jar

```bash
mvn clean verify
```

Compila, roda todos os testes (JUnit 5) e gera o jar único, com as dependências, em
`target/motor-reembolso.jar`. `mvn package` faz o mesmo.

Outras formas de rodar os testes:

```bash
mvn test                              # a suíte inteira
mvn test -Dgroups=RN-005              # só os testes de uma regra de negócio (RN-001 a RN-016)
mvn test -Dtest=ExemploOficialTest    # uma classe
```

Cada teste de regra carrega `@Tag("RN-0NN")` (e `@Tag("AMB-0NN")` quando cobre uma ambiguidade
decidida na spec); por isso `-Dgroups=RN-0NN` roda só os testes daquela regra.

## Rodar

```bash
java -jar target/motor-reembolso.jar calcular --input exemplos/despesas-exemplo.json --output resultado.json
```

- `calcular` é o único comando. `--input` e `--output` são obrigatórios, em qualquer ordem, e cada um
  vale uma vez. Não existe a forma `--input=arquivo`.
- `--politica` e `--cambio` são opcionais (também em qualquer ordem e no máximo uma vez):
  - `--politica politica-v4.json`: política de reembolso por centro de custo. Sem ela vale a política
    v3 embutida (a tabela abaixo).
  - `--cambio cambio.json`: taxas para despesas em moeda estrangeira. Sem ele só existe `BRL`; uma
    despesa em outra moeda é recusada com `COTACAO_INDISPONIVEL`.
  - Os dois arquivos são lidos antes de qualquer despesa. Arquivo inexistente, ilegível ou inválido
    dá código 1 e nenhuma saída.
- `--output` não pode ser o mesmo arquivo de `--input`, `--politica` ou `--cambio`: os arquivos lidos nunca são alterados.
- A saída é gravada só se o cálculo termina inteiro; um arquivo de saída que já existe é
  sobrescrito, e nada é gravado em caso de erro de entrada.
- Caminhos com espaço funcionam (use aspas no terminal).

### Com a política v4 e o câmbio (arquivos do envelope)

```bash
java -jar target/motor-reembolso.jar calcular \
  --input exemplos/envelope/despesas-envelope.json \
  --politica exemplos/envelope/politica-v4.json \
  --cambio exemplos/envelope/cambio.json \
  --output resultado-envelope.json
```

Resultados esperados (spec, seção 7.3, conferidos por `EnvelopeV4Test`):

| Entrada | Despesas | Íntegras / parciais / recusadas | `total_aprovado` | `total_recusado` | Avisos |
|---|---|---|---|---|---|
| `despesas-envelope.json` (`CC-COMERCIAL`), com política e câmbio | 10 | 2 / 5 / 3 | 1143.26 | 1314.26 | 0 |
| `despesas-envelope-cc-desconhecido.json` (`CC-SUPORTE-N2`), com política e câmbio | 4 | 2 / 1 / 1 | 373.76 | 250.00 | 1 (`CENTRO_CUSTO_SEM_POLITICA`) |
| `despesas-exemplo.json`, só com `--politica` | 14 | 5 / 2 / 7 | 351.43 | 1510.41 | 0 |

### Códigos de saída

| Código | Quando |
|---|---|
| `0` | Sucesso, inclusive com despesas recusadas e com a lista `despesas` vazia (são resultado, não erro). |
| `1` | Entrada, política ou câmbio inexistente, ilegível ou inválido no nível do arquivo (JSON malformado, chave repetida, `colaborador` ou `periodo` inválidos, `competencia` inválida, `inicio` depois de `fim`, `despesas` ausente). Mensagem em `stderr`; nenhum arquivo de saída é criado. |
| `2` | Uso incorreto: comando ou opção desconhecida, opção faltando ou repetida, valor faltando, `--output` igual a `--input`, `--politica` ou `--cambio`. Mensagem e linha de uso em `stderr`. |
| `3` | Erro ao gravar a saída (por exemplo, diretório de saída inexistente) ou erro interno inesperado. Mensagem curta em `stderr`, sem pilha de chamadas. |

As mensagens de `stderr` usam a codificação padrão do terminal; em consoles Windows com outra página
de código os acentos podem aparecer trocados. Os arquivos de entrada e de saída são sempre UTF-8.

## Formato

**Entrada** (`exemplos/despesas-exemplo.json` é a referência): `colaborador.id` (texto),
`periodo` (`competencia` no formato `AAAA-MM`, `inicio` e `fim` em `AAAA-MM-DD`) e a lista
`despesas`, cada uma com `id`, `data`, `categoria`, `valor`, `tem_nota_fiscal` e, opcionalmente,
`descricao`, `fornecedor`, `em_viagem`, `quantidade_diarias` e `moeda` (três letras, `BRL` se
ausente). O centro de custo vem em `colaborador.centro_custo` (opcional). Formato dos arquivos de
política e de câmbio: seção 4.3 da spec; exemplos em `exemplos/envelope/`.

**Saída** (seção 4.2 da spec): `colaborador`, `periodo`, `avisos`, `resultados` e `totais`, nessa
ordem. Cada item de `resultados` traz `id`, `data`, `categoria`, `valor_original`, `valor_aprovado`,
`valor_recusado`, `status` (`aprovada_integral`, `aprovada_parcial` ou `recusada`), `em_viagem`,
`limite_aplicado` e `motivos` (vazia se integral; senão, exatamente um motivo com `codigo` e
`descricao`). Em despesa de moeda estrangeira, `valor_original` e os demais valores ficam em reais e
saem também `moeda`, `valor_na_moeda`, `taxa_cambio` e `data_cotacao`, logo depois de `valor_original`
(despesa em reais não traz esses campos). Há um resultado por despesa da entrada, na mesma ordem, inclusive para despesas
inválidas e `id` repetidos.

Formatação do JSON de saída: UTF-8, indentação de dois espaços, quebra de linha `\n` e uma quebra
no fim do arquivo; valores monetários sempre com duas casas (`60.00`, `0.00`, nunca `60`); campos que
a spec manda nulos saem `null`. A mesma entrada gera sempre o mesmo arquivo, byte a byte.

## A política em uma tabela

Esta é a política **v3 embutida**, usada quando não se passa `--politica`. Com `--politica`, os limites,
a periodicidade e a categoria `representacao` vêm do arquivo, por centro de custo (centro não cadastrado
usa o `padrao` e gera aviso); nenhum limite da v4 está no código.

| Categoria | Limite por dia | Em viagem (×1,5) | Observação |
|---|---|---|---|
| `alimentacao` | 60,00 (saldo diário compartilhado) | 90,00 | |
| `transporte_urbano` | 80,00 (saldo diário compartilhado) | 120,00 | |
| `hospedagem` | 250,00 por diária, por despesa | 375,00 por diária | `quantidade_diarias` (padrão 1) |
| outras (por exemplo `coworking`) | não reembolsável | | `CATEGORIA_NAO_REEMBOLSAVEL` |

Despesa acima de 100,00 exige nota fiscal. Os detalhes (arredondamento, duplicatas, estornos,
competência, ordem das regras) estão na spec; este README não é fonte de regra de negócio.

## Resultado do exemplo oficial

Para `exemplos/despesas-exemplo.json`: 14 despesas, 3 aprovadas integralmente, 4 parcialmente e 7
recusadas; `total_aprovado` 585.43, `total_recusado` 1276.41 e `total_estornos_ignorados` -45.00.
O resultado esperado de cada despesa, escrito à mão a partir da tabela 7.1 da spec, está em
`src/test/resources/exemplo-oficial-esperado.json` e é conferido por `ExemploOficialTest`.

## Como o projeto foi construído (SDD)

| Documento | Papel |
|---|---|
| [`specs/001-motor-reembolso/spec.md`](specs/001-motor-reembolso/spec.md) | **O quê** (versão 2.0): regras RN-001 a RN-016, ambiguidades AMB-001 a AMB-039, tabelas de casos 7.1, 7.2 e 7.3. |
| [`specs/001-motor-reembolso/plan.md`](specs/001-motor-reembolso/plan.md) | **Como**: arquitetura e decisões técnicas (DT-001 a DT-014). |
| [`specs/001-motor-reembolso/tasks.md`](specs/001-motor-reembolso/tasks.md) | **Em que ordem**: T-001 a T-040, cada uma com critério de aceite, hash do commit e a matriz de cobertura RN → task → teste → commit. |
| [`specs/001-motor-reembolso/DECISIONS.md`](specs/001-motor-reembolso/DECISIONS.md) | Log de decisões que mudaram a spec (D-001 a D-006). |
| [`CLAUDE.md`](CLAUDE.md) | Convenções lidas pelo Claude Code no início de cada sessão. |

A cadeia é **RN → task → commit → teste**: cada commit cita a task (`feat(T-003): ...`), cada teste
leva a tag da regra e o nome começa pelo ID dela. A tabela 7.2 da spec tem um teste por linha, em
`Tabela72VariacoesTest` (mapeamento no fim do `tasks.md`).

## Estrutura do código

```
src/main/java/reembolso/
├── Main.java, Cli.java, Argumentos.java   # linha de comando e códigos de saída
├── entrada/                               # leitor do JSON (Jackson em modo token), erro de arquivo
├── nucleo/                                # regras de negócio, sem JSON nem arquivo
└── saida/                                 # escritor do JSON (JsonGenerator)
src/test/java/reembolso/                   # testes por regra, tabela 7.2, exemplo oficial, CLI
exemplos/despesas-exemplo.json             # entrada oficial de referência
exemplos/envelope/                         # política v4, câmbio e despesas do envelope (Desafio 2)
docs/                                      # sessões exportadas e relatório do desafio
```
