# Spec — Motor de Cálculo de Reembolso

**Versão:** 2.0 · **Status:** Aprovada (Desafio 2, política v4; autorizada pelo autor em 2026-12-06) · **Última alteração:** 2026-12-06

> **Regra de ouro deste arquivo:** ele descreve o QUÊ e o PORQUÊ. Nenhuma linha
> aqui pode citar linguagem, biblioteca, classe, função ou estrutura de pasta.
> Se apareceu solução, o lugar dela é o `plan.md`.
>
> **Teste de aceitação da própria spec:** uma pessoa que nunca viu o projeto
> consegue, lendo só este arquivo, verificar se o sistema está correto?

**Convenções deste documento.** "Despesa" é um item da lista `despesas` da entrada.
"Ordem do arquivo" é a ordem em que as despesas aparecem nessa lista. Todo valor
monetário da saída, de todo limite e de todo total está em reais (BRL): a despesa em outra
moeda é convertida antes de qualquer regra de valor (RN-015). Cada ambiguidade da política
está na seção 6 com a decisão e a justificativa; as regras da seção 5 referenciam essas
ambiguidades.

**O que mudou da versão 1.4 para a 2.0 (Política v4, D-005 e D-006).** Os limites deixam de
ser constantes: vêm de um arquivo de política, por centro de custo (RN-014). A despesa pode
estar em moeda estrangeira e é convertida pela taxa da data da despesa, lida de um arquivo de
câmbio (RN-015). Estão alteradas ou ampliadas as regras RN-001, RN-002, RN-003, RN-005, RN-006,
RN-008, RN-009, RN-010, RN-011, RN-012 e RN-013, e a ordem da seção 8. **Sem arquivo de política
e sem arquivo de câmbio, o sistema se comporta exatamente como a versão 1.4** (política v3
embutida, só reais): a seção 7.1 e o exemplo oficial continuam valendo nesse modo (AMB-036,
AMB-037).

---

## 1. Problema

A empresa reembolsa despesas de colaboradores conferindo, à mão, cada item de uma
planilha contra a Política de Reembolso de Despesas (v3 e, a partir da versão 2.0 desta
spec, v4). O processo é lento e produz
resultados diferentes conforme quem confere. A política, escrita pelo RH, é ambígua
em vários pontos e pressupõe informações que a planilha não traz (por exemplo, se o
colaborador estava em viagem), então duas pessoas honestas chegam a valores diferentes
para a mesma despesa.

## 2. Objetivo

Dado o conjunto de despesas de um colaborador em um período de competência, o sistema
informa, para cada despesa, quanto é reembolsável e por quê, e o total do período,
sempre da mesma forma para a mesma entrada, com todas as interpretações da política
escritas neste documento.

## 3. Fora de escopo

Este sistema:

- Não infere se o colaborador estava em viagem a partir de descrição, fornecedor,
  datas de hospedagem ou qualquer outro dado (RN-006, AMB-007).
- Não extrai a quantidade de diárias de texto livre (RN-003, AMB-004).
- Não compensa estornos nem os vincula a uma despesa original (RN-010, AMB-013).
- Não confere a autenticidade nem o conteúdo da nota fiscal; apenas considera se ela
  existe, conforme informado.
- Não trata despesas lançadas fora do período como pertencentes a outro período e não
  as reencaminha; apenas as recusa (RN-007).
- Não acumula saldo não utilizado entre dias nem entre períodos (RN-001).
- Não reordena despesas: a ordem do arquivo é a única ordem usada para decidir quem
  consome saldo, qual duplicata é preservada e qual repetição de `id` é a primeira.
- Não detecta duplicatas aproximadas (valores ou textos parecidos); só as idênticas
  no critério da RN-008.
- Não distingue dia útil, fim de semana ou plantão, nem número de pessoas em uma
  refeição (AMB-016).
- Não processa mais de um colaborador nem mais de um período por arquivo de entrada;
  o comportamento nesse caso não é especificado.
- Não obtém nem atualiza taxas de câmbio nem a política: usa só os arquivos informados na
  execução (seção 4.3) e não confere se o arquivo de câmbio está atualizado.
- Não implementa a fila de aprovação manual (item C do comunicado do RH sobre a política v4):
  nenhum valor fica retido aguardando o gestor, e o `status` continua sendo um dos três da
  seção 4.2. Se vier a ser implementada, será outra versão da spec (D-006).
- Não efetua pagamento, não notifica ninguém e não corrige dados da entrada.

## 4. Entrada e saída

### 4.1 Entrada

**Entrada:** conforme `exemplos/despesas-exemplo.json`. O formato original é aceito sem
nenhuma alteração. Campos e significado:

| Campo | Tipo | Significado | Obrigatório |
|---|---|---|---|
| `colaborador` | objeto | Dados do colaborador. Deve ser um objeto JSON; caso contrário, a entrada é rejeitada (RN-012). | sim |
| `colaborador.id` | texto | Identificador do colaborador. Repetido na saída. Ausente, `null` ou de outro tipo: a entrada é rejeitada (RN-012). | sim |
| `colaborador.nome` | texto | Nome. Informativo; não influencia nenhuma regra. | não |
| `colaborador.centro_custo` | texto | Centro de custo. **Escolhe a tabela de limites do arquivo de política (RN-014).** Só tem efeito quando a execução usa um arquivo de política com centros de custo cadastrados; sem esse arquivo é ignorado, qualquer que seja o tipo. Ausente, `null`, vazio ou que não seja texto vale "não informado" (AMB-024); nunca invalida a entrada. | não |
| `periodo` | objeto | Período de apuração. Deve ser um objeto JSON; caso contrário, a entrada é rejeitada (RN-012). | sim |
| `periodo.competencia` | texto `AAAA-MM` | Mês de competência. Deve ser texto no formato `AAAA-MM` com mês de calendário válido (01 a 12); caso contrário, a entrada é rejeitada (RN-012). Usado só para conferir coerência com `inicio` e `fim` (RN-007). | sim |
| `periodo.inicio` | data `AAAA-MM-DD` | Primeiro dia aceito, inclusive. | sim |
| `periodo.fim` | data `AAAA-MM-DD` | Último dia aceito, inclusive. | sim |
| `despesas` | lista | Despesas do colaborador, na ordem que importa para as regras. Pode estar vazia (RN-012). | sim |
| `despesas[].id` | texto | Identificador da despesa, repetido na saída. Deve ser único no arquivo: a segunda ocorrência de um `id` e as seguintes são inválidas (RN-012). | sim |
| `despesas[].data` | data `AAAA-MM-DD` | Dia em que a despesa ocorreu. É a única data da despesa (AMB-010). | sim |
| `despesas[].categoria` | texto | Categoria da despesa. Diferenças de maiúsculas e minúsculas são ignoradas (RN-009). | sim |
| `despesas[].descricao` | texto | Descrição livre. Usada só na comparação de duplicatas (RN-008); ausente vale texto vazio; presente e que não seja texto, ou `null`, invalida a despesa (RN-012). | não |
| `despesas[].fornecedor` | texto | Fornecedor. Usado só na comparação de duplicatas (RN-008); ausente vale texto vazio; presente e que não seja texto, ou `null`, invalida a despesa (RN-012). | não |
| `despesas[].valor` | número | Valor da despesa **na moeda da despesa** (reais quando `moeda` falta ou é `BRL`). Pode ter mais de duas casas; é arredondado conforme RN-011 e depois convertido para reais (RN-015). Negativo indica estorno (RN-010). Número de tamanho extremo (ver "Tamanho dos números" abaixo) invalida a despesa (RN-012, AMB-022). | sim |
| `despesas[].tem_nota_fiscal` | verdadeiro/falso | Indica se há nota fiscal. | sim |
| `despesas[].quantidade_diarias` | inteiro positivo | **Extensão nossa.** Número de diárias cobertas por uma despesa de hospedagem. Ausente significa 1 (RN-003). **Só é lido e validado em despesa de hospedagem:** nas demais categorias é ignorado, inclusive `null` e `2.0`. Em hospedagem, deve ser escrito como número inteiro, sem parte decimal nem expoente (`2` vale; `2.0` não). | não |
| `despesas[].em_viagem` | verdadeiro/falso | **Extensão nossa.** Indica que a despesa ocorreu com o colaborador em viagem. Ausente significa falso (RN-006). Presente e que não seja verdadeiro/falso, ou `null`, invalida a despesa (RN-012). | não |
| `despesas[].moeda` | texto (ISO 4217) | **Extensão da política v4.** Moeda do `valor`: três letras ASCII (`A` a `Z`; letra acentuada não vale), sem distinção de maiúsculas e minúsculas (`eur` vale `EUR`). Ausente significa `BRL` (RN-015). Presente e que não seja texto de três letras, ou `null`, invalida a despesa (RN-012, AMB-029). | não |

**Extensões ao formato original.** `quantidade_diarias` e `em_viagem` não existem no
formato original; são acréscimos nossos, necessários porque a política pressupõe
informações que o formato original não traz (AMB-004, AMB-007). `moeda` é acréscimo da política
v4 (RN-015). Todos são opcionais: um arquivo sem eles, como `exemplos/despesas-exemplo.json`, é
válido e é tratado como se estivessem no valor padrão. Campos desconhecidos na entrada são
ignorados.

**Campos opcionais e chaves repetidas.** Nos campos opcionais de cada despesa (`descricao`,
`fornecedor`, `em_viagem`, `moeda` e, **somente em despesa de hospedagem**, `quantidade_diarias`), a
**ausência** da chave usa o padrão indicado; um campo **presente** com tipo incorreto, ou com
`null`, invalida a despesa (RN-012). Em despesa de outra categoria, `quantidade_diarias` é
ignorado, qualquer que seja o seu valor (inclusive `null` e `2.0`). `colaborador.nome` não é validado, pois não
influencia nenhuma regra; `colaborador.centro_custo` também não é validado como erro, mas escolhe a
tabela de limites quando há arquivo de política (RN-014). Um objeto com a mesma chave repetida, em qualquer nível,
invalida o arquivo inteiro (RN-012).

**Tamanho dos números.** Um número bem formado, por maior que seja, nunca torna o arquivo
ilegível: ele é conferido individualmente, tal como foi escrito, contra os limites de tamanho da
RN-012 (AMB-022). Os limites são três: no máximo 1.000 dígitos no coeficiente; expoente escrito
entre −1.000 e +1.000; no máximo 1.000 dígitos na parte inteira do valor. Um número que passa
de qualquer um deles é "de tamanho extremo". Em `valor`, e em `quantidade_diarias` de despesa de
hospedagem, ele invalida a despesa; em um campo que o sistema ignora, não tem efeito. Número
**mal formado** (`1E`, `1.`, `.5`, `01`, `+1`) continua tornando o arquivo ilegível.

### 4.2 Saída

**Saída:** definida por mim. Estrutura e significado de cada campo:

| Campo | Tipo | Significado |
|---|---|---|
| `colaborador.id` | texto | Identificador do colaborador, copiado da entrada. |
| `periodo` | objeto | `competencia`, `inicio` e `fim`, copiados da entrada. |
| `avisos` | lista | Observações que não impedem o cálculo (a inconsistência de competência da RN-007 e a política padrão aplicada por falta de centro de custo cadastrado, RN-014). Cada aviso tem `codigo` e `descricao`. Lista vazia se não houver. Havendo os dois, saem nesta ordem: `COMPETENCIA_INCONSISTENTE`, depois `CENTRO_CUSTO_SEM_POLITICA`. |
| `resultados` | lista | Exatamente um item por despesa da entrada, na mesma ordem e na mesma quantidade, inclusive para despesas inválidas e para `id` repetidos. |
| `resultados[].id` | texto | Identificador da despesa, copiado da entrada. Se a entrada repetiu um `id`, ele aparece repetido; a posição na lista identifica a despesa. |
| `resultados[].data` | data | Data da despesa. |
| `resultados[].categoria` | texto | Categoria em minúsculas, como usada pelas regras. |
| `resultados[].valor_original` | número ou nulo | **Em reais.** Valor da despesa após arredondamento a duas casas (RN-011) e, se a moeda não é `BRL`, após a conversão (RN-015). Para estornos, o valor negativo. Nulo se o `valor` não pôde ser lido, inclusive quando é um número de tamanho extremo (RN-012, AMB-022), e nulo em despesa de moeda estrangeira recusada antes de a conversão terminar, isto é, por valor zero, sem cotação (`COTACAO_INDISPONIVEL`) ou porque o valor em reais dá 0,00 (RN-015, AMB-035). |
| `resultados[].moeda` | texto | **Só em despesa de moeda estrangeira** (moeda diferente de `BRL`, lida e válida): a moeda em maiúsculas. Em despesa em `BRL` (ou sem `moeda`), ou com `moeda` inválida, os quatro campos de câmbio **não aparecem**, e a saída fica idêntica à da versão 1.4 (AMB-035). |
| `resultados[].valor_na_moeda` | número ou nulo | Só em despesa de moeda estrangeira: o `valor` arredondado a duas casas na moeda da despesa, antes da conversão. Nulo se o `valor` não pôde ser lido. |
| `resultados[].taxa_cambio` | número ou nulo | Só em despesa de moeda estrangeira: a taxa usada (reais por uma unidade da moeda), como está no arquivo de câmbio. Nula se não houve conversão. |
| `resultados[].data_cotacao` | data ou nulo | Só em despesa de moeda estrangeira: a data da cotação usada, que pode ser anterior à data da despesa (RN-015, AMB-030). Nula se não houve conversão. |
| `resultados[].valor_aprovado` | número ≥ 0 | Em reais. Quanto será reembolsado desta despesa. |
| `resultados[].valor_recusado` | número ≥ 0 | Em reais. Parte do valor positivo que não será reembolsada. Para estornos, 0.00. |
| `resultados[].status` | texto | `aprovada_integral`, `aprovada_parcial` ou `recusada`. |
| `resultados[].em_viagem` | verdadeiro/falso | Condição de viagem declarada na despesa; falso se ausente. |
| `resultados[].limite_aplicado` | número ou nulo | Em reais. Limite que valeu para esta despesa, na política do centro de custo (RN-014): o teto do dia (categorias com saldo diário, como alimentação, transporte e representação) ou o teto da despesa (hospedagem), já com a ampliação de viagem, se houver. Nulo quando a despesa foi recusada antes de o limite ser determinado, inclusive quando a categoria não é reembolsável para o centro de custo (limite 0,00 na política, AMB-026). |
| `resultados[].motivos` | lista | Vazia se `aprovada_integral`. Nos demais casos, exatamente um motivo (o primeiro impedimento na ordem da seção 8) com `codigo` e `descricao` legível. |
| `totais.quantidade_despesas` | inteiro | Número de despesas na entrada. |
| `totais.aprovadas_integralmente` | inteiro | Despesas com status `aprovada_integral`. |
| `totais.aprovadas_parcialmente` | inteiro | Despesas com status `aprovada_parcial`. |
| `totais.recusadas` | inteiro | Despesas com status `recusada`. |
| `totais.total_aprovado` | número | Em reais. Soma de `valor_aprovado`. |
| `totais.total_recusado` | número | Em reais. Soma de `valor_recusado`. |
| `totais.total_estornos_ignorados` | número ≤ 0 | Em reais. Soma dos valores negativos que foram recusados como estorno, já convertidos (RN-010). |

Campos que não puderam ser lidos de uma despesa inválida (RN-012) aparecem como nulos, com
uma exceção: `valor_aprovado` e `valor_recusado` saem sempre numéricos e valem 0.00 quando o
`valor` não pôde ser lido (essa despesa não contribui com valor monetário para nenhum total).
Se a lista `despesas` estiver vazia, `resultados` é uma lista vazia, todas as contagens valem
0 e todos os totais monetários valem 0.00.
Todo valor monetário da saída tem no máximo duas casas decimais (a `taxa_cambio` não é valor
monetário e sai como está no arquivo de câmbio).

**Códigos de motivo:**

| Código | Quando |
|---|---|
| `DADOS_INVALIDOS` | A despesa não passou na validação (RN-012), inclusive por `id` repetido e por `moeda` inválida; a descrição diz o que está inválido. |
| `COTACAO_INDISPONIVEL` | Despesa em moeda estrangeira sem cotação utilizável no arquivo de câmbio (RN-015, AMB-030, AMB-031). |
| `VALOR_NEGATIVO` | Estorno (RN-010). |
| `FORA_DA_COMPETENCIA` | Data fora do período (RN-007). |
| `CATEGORIA_NAO_REEMBOLSAVEL` | Categoria fora da política aplicada ou com limite 0,00 nela (RN-009, RN-014). |
| `NOTA_FISCAL_AUSENTE` | Nota fiscal obrigatória e ausente (RN-005). |
| `DUPLICATA` | Repetição de uma despesa anterior; a descrição cita o `id` da ocorrência preservada (RN-008). |
| `VIAGEM_INCONSISTENTE` | Despesas da mesma categoria e data com condições de viagem diferentes; a descrição cita os `id` envolvidos (RN-006). |
| `SALDO_DIARIO_ESGOTADO` | O saldo do dia já foi totalmente consumido por despesas anteriores (RN-001, RN-002). |
| `LIMITE_EXCEDIDO` | Parte do valor passa do limite ou do saldo restante (RN-001 a RN-004). |

Códigos de aviso: `COMPETENCIA_INCONSISTENTE` (RN-007) e `CENTRO_CUSTO_SEM_POLITICA` (RN-014):
o segundo só aparece quando a execução usa um arquivo de política com ao menos um centro de custo
cadastrado e o centro do colaborador não está nele, ou não foi informado (AMB-023, AMB-024).

**Exemplo.** Entrada com três despesas do exemplo oficial (`d-001`, `d-002` e `d-004`),
mesmo colaborador e período:

```json
{
  "colaborador": { "id": "c-0417" },
  "periodo": { "competencia": "2026-07", "inicio": "2026-07-01", "fim": "2026-07-31" },
  "despesas": [
    { "id": "d-001", "data": "2026-07-03", "categoria": "alimentacao", "descricao": "Almoco com cliente", "fornecedor": "Restaurante Tavola", "valor": 72.50, "tem_nota_fiscal": true },
    { "id": "d-002", "data": "2026-07-03", "categoria": "alimentacao", "descricao": "Jantar apos reuniao", "fornecedor": "Cantina do Porto", "valor": 38.00, "tem_nota_fiscal": true },
    { "id": "d-004", "data": "2026-07-06", "categoria": "transporte_urbano", "descricao": "Corrida hotel", "fornecedor": "TaxiApp", "valor": 100.01, "tem_nota_fiscal": false }
  ]
}
```

Saída esperada:

```json
{
  "colaborador": { "id": "c-0417" },
  "periodo": { "competencia": "2026-07", "inicio": "2026-07-01", "fim": "2026-07-31" },
  "avisos": [],
  "resultados": [
    { "id": "d-001", "data": "2026-07-03", "categoria": "alimentacao",
      "valor_original": 72.50, "valor_aprovado": 60.00, "valor_recusado": 12.50,
      "status": "aprovada_parcial", "em_viagem": false, "limite_aplicado": 60.00,
      "motivos": [ { "codigo": "LIMITE_EXCEDIDO", "descricao": "Despesa de 72.50 excede o saldo diário de 60.00; reembolsado 60.00." } ] },
    { "id": "d-002", "data": "2026-07-03", "categoria": "alimentacao",
      "valor_original": 38.00, "valor_aprovado": 0.00, "valor_recusado": 38.00,
      "status": "recusada", "em_viagem": false, "limite_aplicado": 60.00,
      "motivos": [ { "codigo": "SALDO_DIARIO_ESGOTADO", "descricao": "O saldo diário de alimentação de 2026-07-03 já foi consumido por despesas anteriores." } ] },
    { "id": "d-004", "data": "2026-07-06", "categoria": "transporte_urbano",
      "valor_original": 100.01, "valor_aprovado": 0.00, "valor_recusado": 100.01,
      "status": "recusada", "em_viagem": false, "limite_aplicado": null,
      "motivos": [ { "codigo": "NOTA_FISCAL_AUSENTE", "descricao": "Valor acima de 100.00 exige nota fiscal." } ] }
  ],
  "totais": {
    "quantidade_despesas": 3, "aprovadas_integralmente": 0, "aprovadas_parcialmente": 1,
    "recusadas": 2, "total_aprovado": 60.00, "total_recusado": 150.51,
    "total_estornos_ignorados": 0.00
  }
}
```

### 4.3 Arquivos de política e de câmbio (versão 2.0)

Além do arquivo de despesas, a execução pode receber, **opcionalmente e cada um por conta
própria**, um arquivo de política e um arquivo de câmbio (D-005, D-006, AMB-036).

- **Sem arquivo de política:** vale a política v3 embutida, um único conjunto de limites para
  todos: `alimentacao` 60,00 por dia, `transporte_urbano` 80,00 por dia, `hospedagem` 250,00 por
  diária, acréscimo de viagem de 50% e nota fiscal acima de 100,00. É o `padrao` do arquivo v4.
  Não há centros de custo, então `colaborador.centro_custo` é ignorado e nenhum aviso de centro
  de custo é emitido.
- **Sem arquivo de câmbio:** não há nenhuma taxa. Só despesas em `BRL` (ou sem `moeda`) são
  calculadas; a despesa em outra moeda é recusada com `COTACAO_INDISPONIVEL` (RN-015).
- **Sem nenhum dos dois:** o sistema se comporta como na versão 1.4.

**Formato do arquivo de política** (referência: `exemplos/envelope/politica-v4.json`):

| Campo | Significado | Obrigatório |
|---|---|---|
| `versao` | Texto. Informativo. | sim |
| `vigencia` | Data `AAAA-MM-DD` válida. Informativa: não altera nenhum cálculo (AMB-038). | sim |
| `moeda_base` | Deve ser o texto `BRL`; outro valor torna o arquivo inválido. | sim |
| `nota_fiscal_obrigatoria_acima_de` | Número maior que zero, com no máximo duas casas: o limiar da RN-005. | sim |
| `acrescimo_em_viagem_percentual` | Número inteiro ≥ 0: acréscimo de viagem em % (50 vale fator 1,50, RN-006). | sim |
| `padrao` | Objeto: categoria → regra. É a política dos centros de custo que não têm tabela e a base de todos os outros (RN-014). | sim |
| `centros_custo` | Objeto: centro de custo → (objeto: categoria → regra). Pode ser vazio ou ausente. | não |

Cada **regra de categoria** é um objeto com `limite` (número ≥ 0 com no máximo duas casas; `0.00`
significa "não reembolsável", AMB-026) e `periodicidade` (`dia` ou `diaria`; `observacao`, se
houver, é só informativa). `dia` é o saldo diário compartilhado por data (RN-001, RN-002, RN-016);
`diaria` é o limite por despesa multiplicado por `quantidade_diarias` (RN-003). A `hospedagem`
deve ser `diaria` e toda outra categoria deve ser `dia` (AMB-028). Os nomes de categoria são
comparados sem distinção de maiúsculas e minúsculas, como na RN-009; os de centro de custo, com
distinção (AMB-024). "Inteiro" e "no máximo duas casas" valem pelo **texto escrito**, como na
RN-003: `acrescimo_em_viagem_percentual` escrito `50.0` ou `5E1` é inválido; `limite` e
`nota_fiscal_obrigatoria_acima_de` escritos com mais de duas casas decimais (`60.000`) são inválidos
(AMB-039). Duas categorias que só diferem na caixa, no mesmo bloco, tornam o arquivo
inválido.

**Formato do arquivo de câmbio** (referência: `exemplos/envelope/cambio.json`):

| Campo | Significado | Obrigatório |
|---|---|---|
| `moeda_base` | Deve ser `BRL`. | sim |
| `taxas` | Objeto: data `AAAA-MM-DD` válida → objeto: moeda (três letras maiúsculas, diferente de `BRL`) → taxa (número maior que zero). | sim |
| `fonte`, `observacao` | Informativos. | não |

A taxa é "reais por uma unidade da moeda" (AMB-032): `valor em reais = valor × taxa`. Pode haver
datas sem cotação (fins de semana, feriados) e datas em que falta uma moeda.

**Arquivos inválidos.** Um arquivo de política ou de câmbio ilegível, com chave repetida em
qualquer objeto, com número de tamanho extremo (RN-012, AMB-022), ausente ou inexistente, ou que
descumpra uma regra das tabelas acima não produz resultado: o sistema informa o erro de forma
legível, como na entrada de despesas inválida no nível do arquivo, antes de examinar qualquer
despesa. Campos desconhecidos são ignorados.

## 5. Regras de negócio

Cada regra recebe um ID (`RN-001`, ...). As tasks vão referenciar esses IDs. A ordem em
que as regras se aplicam a uma mesma despesa está na seção 8. Nas RN-001, RN-002, RN-003,
RN-005 e RN-006, os números citados (60, 80, 250, 100, 50%) são os da **política padrão**
(v3 embutida ou `padrao` do arquivo v4); com um arquivo de política valem os da tabela do centro
de custo (RN-014), e os exemplos de aceite dessas regras são os da política padrão. Todo valor
em jogo nas regras de valor é o valor em reais, depois da conversão (RN-015).

### RN-001 — Limite diário de alimentação

**Regra:** Despesas de alimentação de uma mesma data compartilham um saldo diário de
R$ 60,00 por colaborador. Cada despesa elegível, na ordem do arquivo, consome do saldo
até o mínimo entre o seu valor e o saldo restante; o que passa do saldo restante não é
reembolsado. O saldo de um dia não acumula para o dia seguinte. O saldo não é dividido
entre almoço e jantar.
**Origem:** política do RH, item 1 (e item 4); AMB-001, AMB-002
**Aceite:**
- `d-001` (72,50) e `d-002` (38,00), ambas de 03/07: `d-001` recebe 60,00 e `d-002` recebe 0,00 (recusada por saldo esgotado).
- Com a ordem trocada no arquivo, `d-002` recebe 38,00 e `d-001` recebe 22,00.
- `d-006` (54,90) sozinha no dia: recebe 54,90 e o saldo restante do dia é 5,10.
- Um dia com 20,00 de alimentação e o dia seguinte com 100,00: o segundo paga 60,00, sem acréscimo do dia anterior.
- Despesa de alimentação de exatamente 60,00 é paga integralmente; de 60,01 paga 60,00 e recusa 0,01.

### RN-002 — Limite diário de transporte urbano

**Regra:** Transporte urbano tem saldo diário próprio de R$ 80,00 por colaborador,
independente do saldo de alimentação, com o mesmo mecanismo da RN-001.
**Origem:** política do RH, item 2 (e item 4); AMB-001, AMB-002
**Aceite:**
- `d-003` (100,00, 06/07) é elegível e recebe 80,00; recusa 20,00.
- Duas despesas elegíveis de transporte de 50,00 no mesmo dia: a primeira recebe 50,00 e a segunda 30,00.
- Um dia com 60,00 de alimentação e 80,00 de transporte: ambos pagos integralmente (saldos independentes).

### RN-003 — Limite por diária de hospedagem

**Regra:** Hospedagem tem limite de R$ 250,00 por diária. O limite de uma despesa de
hospedagem é 250,00 multiplicado pela `quantidade_diarias`, que é um inteiro positivo
opcional, escrito como número inteiro (sem parte decimal nem expoente: `2` vale, `2.0` não); ausente significa 1. A quantidade nunca é deduzida de descrição ou de outro
texto. O limite vale para cada despesa, sem saldo compartilhado entre despesas.
`quantidade_diarias` em despesa de outra categoria é ignorada.
**Origem:** política do RH, item 3 (e item 4); AMB-004, AMB-017
**Aceite:**
- `d-010` (480,00) sem `quantidade_diarias`: recebe 250,00 e recusa 230,00, mesmo com "2 diarias" na descrição.
- `d-010` com `quantidade_diarias = 2`: recebe 480,00 integralmente.
- Hospedagem de 800,00 com `quantidade_diarias = 3` e nota fiscal: recebe 750,00 e recusa 50,00.
- `quantidade_diarias` igual a 0, negativo, fracionário (`1.5`), escrito com parte decimal ou expoente (`2.0`, `2e0`) ou de outro tipo (`"2"`, `true`, `null`), em despesa de hospedagem: despesa recusada por dados inválidos (RN-012).
- `d-010` com `quantidade_diarias` escrito como `2`: recebe 480,00; escrito como `2.0`: recusada por `DADOS_INVALIDOS`.
- `quantidade_diarias = 5` em despesa de alimentação: ignorada; vale o saldo de 60,00.
- `quantidade_diarias` com valor `2.0` ou `null` em despesa de alimentação: também ignorada, porque o campo só é conferido em hospedagem.

### RN-004 — Reembolso parcial

**Regra:** Quando o valor da despesa passa do limite ou do saldo disponível, o sistema
reembolsa o que cabe e recusa o excedente. Não se recusa a despesa inteira por passar
do limite. O status é `aprovada_integral` se o aprovado é igual ao valor, `aprovada_parcial`
se está entre zero e o valor, e `recusada` se o aprovado é zero. Para toda despesa de
valor positivo, `valor_aprovado + valor_recusado = valor_original`.
**Origem:** política do RH, item 4; AMB-003
**Aceite:**
- `d-014` (61,00): aprovado 60,00, recusado 1,00, status `aprovada_parcial`, motivo `LIMITE_EXCEDIDO`.
- `d-002`: aprovado 0,00 por saldo esgotado tem status `recusada` e motivo `SALDO_DIARIO_ESGOTADO`.
- A soma `aprovado + recusado` é igual ao `valor_original` em todas as despesas de valor positivo do exemplo.

### RN-005 — Nota fiscal

**Regra:** A nota fiscal é obrigatória quando o valor original da despesa **em reais** (após o
arredondamento da RN-011, depois da conversão da RN-015 e antes de qualquer limite) é **maior que**
o limiar da política aplicada (R$ 100,00 na política padrão). Exatamente o limiar não exige nota.
Uma despesa de 40,00 USD que vale 220,00 em reais exige nota (AMB-034). Quando a nota é obrigatória e `tem_nota_fiscal` é
falso, a despesa é recusada integralmente. A exigência é a mesma durante viagens.
**Origem:** política do RH, item 5; AMB-005, AMB-006
**Aceite:**
- `d-003` (100,00, sem nota): não exige nota; é avaliada pelo limite (recebe 80,00).
- `d-004` (100,01, sem nota): recusada integralmente, motivo `NOTA_FISCAL_AUSENTE`.
- `d-013` (690,00, sem nota): recusada integralmente, motivo `NOTA_FISCAL_AUSENTE`.
- `d-010` (480,00, com nota): a nota é obrigatória e existe; segue para o limite.
- Valor 100,004 sem nota: arredonda para 100,00, não exige nota. Valor 100,005 sem nota: arredonda para 100,01, exige nota e é recusada.
- Despesa de transporte de 110,00 sem nota, com `em_viagem` verdadeiro: continua recusada.
- Despesa de transporte de 40,00 `USD` sem nota, com cotação 5,50: vale 220,00 em reais, exige nota e é recusada por `NOTA_FISCAL_AUSENTE`; de 14,50 `EUR` sem nota, com cotação 5,88: vale 85,26, não exige nota.

### RN-006 — Viagem

**Regra:** Cada despesa pode trazer `em_viagem`; ausente significa falso. Quando
verdadeiro, os limites de reembolso da despesa são ampliados no percentual da política
aplicada (50% na política padrão): alimentação R$ 90,00 por dia, transporte R$ 120,00 por dia e
hospedagem R$ 375,00 por diária; a mesma ampliação vale para as demais categorias da política
(por exemplo, `representacao`, RN-016). A ampliação não altera a regra de nota fiscal (RN-005). O sistema nunca deduz viagem
da descrição, do fornecedor ou de outros dados.
Todas as despesas de mesma categoria e mesma data que chegarem ao passo 5 da seção 8
devem ter a mesma condição de viagem. Se houver divergência, todas as despesas desse
grupo são recusadas, com motivo `VIAGEM_INCONSISTENTE`, sem consumir saldo, até que a
entrada seja corrigida. Isto vale para todas as categorias, inclusive a hospedagem (D-004): embora cada despesa de hospedagem tenha o seu próprio limite e não divida saldo (RN-003, AMB-017), duas hospedagens da mesma data devem concordar sobre a viagem, porque a ampliação do limite depende dessa condição.
**Origem:** política do RH, item 6; AMB-007, AMB-008, AMB-009
**Aceite:**
- Exemplo sem o campo: nenhuma despesa recebe limite ampliado; `d-014` (61,00) recebe 60,00.
- `d-014` com `em_viagem` verdadeiro: recebe 61,00 integralmente.
- `d-001` e `d-002` ambas com `em_viagem` verdadeiro: saldo do dia 90,00; `d-001` recebe 72,50 e `d-002` recebe 17,50.
- `d-001` verdadeiro e `d-002` ausente: ambas recusadas, `VIAGEM_INCONSISTENTE`, 0,00 cada; despesas de alimentação de outras datas não são afetadas.
- `d-003` e `d-004` com `em_viagem` verdadeiro: `d-003` recebe 100,00 (limite 120,00); `d-004` continua recusada por nota fiscal.
- Hospedagem com uma diária e `em_viagem` verdadeiro: teto 375,00; com `quantidade_diarias = 2`, 750,00.
- `d-011` (café do hotel) sem o campo: limite normal, apesar de "hotel" na descrição e da hospedagem `d-010` no dia anterior.
- `em_viagem` ausente vale falso; `em_viagem` presente com valor que não seja verdadeiro/falso (texto, número ou `null`): despesa recusada por dados inválidos (RN-012).
- Uma despesa de alimentação do mesmo dia recusada antes do passo 5 (por exemplo, por falta de nota) não entra no grupo: não gera `VIAGEM_INCONSISTENTE` nas demais.
- Duas despesas de hospedagem da mesma data, uma com `em_viagem` verdadeiro e outra ausente ou falso: ambas recusadas, `VIAGEM_INCONSISTENTE`, 0,00 cada (D-004). Se as duas concordam (ambas verdadeiras, ou ambas falsas ou ausentes), cada uma é avaliada sozinha contra o seu limite.

### RN-007 — Competência

**Regra:** Uma despesa só é considerada se sua `data` está entre `periodo.inicio` e
`periodo.fim`, ambos inclusive. Despesas fora desse intervalo são recusadas, com motivo
`FORA_DA_COMPETENCIA`. A data usada é sempre a data da despesa, porque a entrada não
traz data de lançamento. `periodo.inicio` e `periodo.fim` decidem a aceitação;
`periodo.competencia` é um rótulo, mas deve ser válida (RN-012). Se `inicio` ou `fim` não pertencem ao mês de
`competencia`, o sistema emite o aviso `COMPETENCIA_INCONSISTENTE` e continua usando
`inicio` e `fim`. Períodos que cobrem só parte do mês de `competencia` são aceitos sem aviso.
**Origem:** política do RH, item 7; AMB-010
**Aceite:**
- `d-008` (15/04): recusada, `FORA_DA_COMPETENCIA`, apesar do texto "lançado com atraso".
- `d-014` (31/07): dentro do período, aceita.
- Com período 01/07 a 31/07: despesas de 01/07 e 31/07 são aceitas; 30/06 e 01/08 são recusadas.
- `inicio` posterior a `fim`: a entrada é rejeitada como um todo (RN-012); `inicio` igual a `fim` é válido.
- `competencia` ausente, que não seja texto, fora do formato `AAAA-MM` ou com mês inexistente (`2026-13`): a entrada é rejeitada (RN-012).
- Exemplo oficial: sem aviso, pois `inicio` e `fim` estão em 2026-07.
- `competencia` 2026-07 com `fim` 2026-08-05: aviso `COMPETENCIA_INCONSISTENTE` e cálculo com o período informado.
- `competencia` 2026-07 com período de 10/07 a 20/07: sem aviso.

### RN-008 — Duplicatas

**Regra:** Entre as despesas que passaram nos passos 1 a 3 da seção 8 (validação,
competência, categoria e nota fiscal), duas são duplicatas quando têm a mesma `data`,
mesma categoria (após normalização da RN-009), mesmo `fornecedor`, mesma `descricao`
(comparação exata de texto), **mesma moeda** e mesmo valor **na moeda da despesa** (após
arredondamento, antes da conversão; AMB-034). Duas despesas com o mesmo valor em moedas
diferentes, ou com valores diferentes que convertem para o mesmo valor em reais, não são
duplicatas. A primeira ocorrência
na ordem do arquivo é preservada e segue as demais regras; cada ocorrência seguinte é
recusada, com motivo `DUPLICATA`, e não consome saldo. `tem_nota_fiscal`, `em_viagem`
e `quantidade_diarias` não entram no critério. Como a nota fiscal é verificada antes,
uma despesa recusada por falta de nota nunca é a ocorrência preservada e não impede que
outra ocorrência devidamente comprovada seja avaliada. Este é um critério operacional:
pode classificar como duplicatas duas despesas legítimas (por exemplo, dois cafés iguais
no mesmo local e dia).
**Origem:** política do RH, item 8; AMB-011
**Aceite:**
- `d-006` e `d-007` (idênticas): `d-006` recebe 54,90; `d-007` é recusada com motivo `DUPLICATA` citando `d-006`, aprovado 0,00.
- Após `d-006` e `d-007`, uma terceira despesa elegível de alimentação de 10,00 no mesmo dia recebe 5,10 (a duplicata não consumiu saldo).
- Três ocorrências idênticas: a primeira é preservada; a segunda e a terceira são recusadas.
- Mesma despesa com fornecedor diferente, ou valor 54,91: não é duplicata.
- Duas despesas de transporte idênticas a `d-004` (100,01) em um dia sem outras despesas de transporte, a primeira sem nota e a segunda com nota: a primeira é recusada por `NOTA_FISCAL_AUSENTE`; a segunda não é duplicata e recebe 80,00.
- As mesmas duas despesas com a ordem invertida (primeira com nota, segunda sem): a primeira recebe 80,00; a segunda é recusada por `NOTA_FISCAL_AUSENTE` (e não por `DUPLICATA`).
- Duas despesas idênticas em `EUR` (mesma data, fornecedor, descrição e valor): a segunda é `DUPLICATA`. A mesma despesa em `EUR` e em `USD`, ou em `EUR` e em `BRL`, com o mesmo número: não é duplicata.

### RN-009 — Categorias

**Regra:** Só são reembolsáveis as categorias que a política aplicada (RN-014) declara com
limite maior que zero. Na política padrão (v3 embutida ou `padrao` do arquivo v4) são `alimentacao`,
`transporte_urbano` e `hospedagem`; um centro de custo pode acrescentar categorias (`representacao`,
RN-016) ou anular uma delas com limite `0.00`. A comparação ignora diferenças entre maiúsculas e
minúsculas; nenhuma outra normalização é feita. Qualquer outra categoria, e a categoria com limite
`0.00` na política aplicada, é recusada, com motivo `CATEGORIA_NAO_REEMBOLSAVEL`, no passo 2 da
seção 8 (antes da nota fiscal), e `limite_aplicado` sai nulo (AMB-026).
**Origem:** política do RH, item 9; AMB-012; política v4, AMB-025, AMB-026
**Aceite:**
- `d-005` (`coworking`, 89,00): recusada, `CATEGORIA_NAO_REEMBOLSAVEL`, aprovado 0,00.
- `d-014` (`ALIMENTACAO`): tratada como `alimentacao` e avaliada normalmente.
- `alimentação` (com acento) ou `alimentacao ` (com espaço no fim): não reconhecidas; recusadas.
- Com a política v4 (ver RN-014): `representacao` em `CC-COMERCIAL` é reembolsável (RN-016), e em `CC-ENG-PLATAFORMA` ou na política padrão é recusada com `CATEGORIA_NAO_REEMBOLSAVEL`.
- Com a política v4: `hospedagem` em `CC-ENG-PLATAFORMA` (limite `0.00`) é recusada com `CATEGORIA_NAO_REEMBOLSAVEL` e `limite_aplicado` nulo, mesmo que também falte a nota fiscal (a categoria vem antes da nota).

### RN-010 — Estornos

**Regra:** Despesas de valor negativo não são reembolsáveis. São recusadas com motivo
`VALOR_NEGATIVO`, com `valor_aprovado` e `valor_recusado` iguais a 0,00, e seu valor
**em reais, já convertido** (RN-015) é somado em `totais.total_estornos_ignorados`. Um estorno em
moeda estrangeira sem cotação é recusado por `COTACAO_INDISPONIVEL` e não entra no total. Não alteram saldo, total aprovado nem
qualquer outra despesa, porque a entrada não permite vincular o estorno a uma despesa
original.
**Origem:** a política do RH não menciona estornos; AMB-013
**Aceite:**
- `d-009` (−45,00, transporte, 11/07): `recusada`, `VALOR_NEGATIVO`, aprovado 0,00, recusado 0,00; `total_estornos_ignorados` = −45,00.
- Uma despesa de transporte de 50,00 no mesmo dia do estorno recebe 50,00, sem abatimento.

### RN-011 — Arredondamento

**Regra:** Valores monetários da entrada são arredondados para duas casas decimais
pela regra decimal de metade para cima (o terceiro dígito 5 ou mais sobe; 4 ou menos
mantém) antes de qualquer outra regra. Na despesa em moeda estrangeira há **dois**
arredondamentos, nesta ordem: o `valor` é arredondado a duas casas na moeda da despesa e o
produto desse valor pela taxa é arredondado a duas casas, na mesma regra (RN-015, AMB-033). Em valor negativo, a regra vale sobre o valor
absoluto: o empate se afasta do zero. Nenhum cálculo posterior usa valor com mais de
duas casas, e o resultado de cada operação não pode diferir em nenhum centavo do cálculo
decimal exato.
**Origem:** a política do RH não menciona arredondamento; AMB-014
**Aceite:**
- `d-011` (33,333): vira 33,33; aprovado 33,33.
- 33,335 vira 33,34. 33,3349 vira 33,33. 0,005 vira 0,01. 0,004 vira 0,00.
- 100,004 vira 100,00 e 100,005 vira 100,01 (efeito na RN-005).
- −0,005 vira −0,01: a despesa é recusada como `VALOR_NEGATIVO` e `total_estornos_ignorados` recebe −0,01. −45,005 vira −45,01.
- −0,004 e 0,004 viram 0,00: a despesa é recusada por `DADOS_INVALIDOS` (valor zero depois de arredondado, RN-012).
- 10,005 `EUR` com taxa 5,00: arredonda para 10,01 e converte para 50,05; com taxa 5,75, 10,01 × 5,75 = 57,5575 vira 57,56. Um valor em moeda estrangeira que arredonda para 0,00 antes da conversão é `DADOS_INVALIDOS`; um que converte para 0,00 (por exemplo, 0,01 com taxa 0,10) é `DADOS_INVALIDOS`.

### RN-012 — Validação da entrada

**Regra:** Uma despesa é inválida, e recusada com motivo `DADOS_INVALIDOS`, se:
- faltar algum campo obrigatório (`id`, `data`, `categoria`, `valor`, `tem_nota_fiscal`), ou ele estar presente como `null`;
- `data` não for uma data válida;
- `valor` não for número (inclusive `null`), for um número de tamanho extremo (ver abaixo) ou for zero depois de arredondado (RN-011);
- `tem_nota_fiscal` ou `em_viagem` não forem verdadeiro/falso (inclusive `null`);
- `quantidade_diarias` for informada em despesa de hospedagem e não for um inteiro positivo escrito como número inteiro, sem parte decimal nem expoente (inclusive `null`; `2.0` e `2e0` são inválidos), ou for um número de tamanho extremo (ver abaixo);
- `descricao` ou `fornecedor` forem informados e não forem texto (inclusive `null`);
- `moeda` for informada e não for texto de exatamente três letras (inclusive `null`; AMB-029);
- o `valor` convertido para reais (RN-015) for zero depois de arredondado;
- o `id` já tiver aparecido em uma despesa anterior do arquivo: a primeira ocorrência do `id` não é afetada por esta condição; cada ocorrência seguinte é recusada, qualquer que seja o seu conteúdo e mesmo que seja idêntica à primeira, e a descrição do motivo cita a posição da primeira ocorrência. A condição depende só do `id`, não de a primeira ocorrência ser válida nos demais aspectos.

Despesa inválida não impede as demais e não consome saldo. Nos campos opcionais da despesa,
a **ausência** usa o padrão definido neste documento; um campo **presente** com tipo incorreto
ou com `null` invalida a despesa. `quantidade_diarias` só é conferida em despesa de hospedagem
(RN-003).

**Número de tamanho extremo (D-003, AMB-022).** Os números da entrada são conferidos como foram
escritos. Um número bem formado é de tamanho extremo se:
- o coeficiente tiver **mais de 1.000 dígitos**: contam todos os dígitos escritos antes do
  expoente, os da parte decimal e os zeros inclusive, sem o sinal e sem o ponto decimal;
- o **expoente escrito** estiver fora do intervalo de −1.000 a +1.000;
- a **parte inteira do valor**, depois de aplicado o expoente, tiver mais de 1.000 dígitos (zeros
  à esquerda não contam; o valor zero nunca excede este limite).

Cada limite vale por si; basta ultrapassar um. Os números de tamanho extremo são conferidos
**antes de qualquer arredondamento ou cálculo**, e um deles em uma despesa não impede o
cálculo das demais. O número exatamente nos limites (por exemplo, 1.000 dígitos, expoente
+1.000 ou −1.000, 1.000 dígitos inteiros) é aceito como número comum. Um número bem formado
nunca invalida o arquivo por ser grande; só a sintaxe malformada o faz.

Quando o `valor` não pôde ser lido (ausente, `null`, não numérico ou de tamanho extremo),
`valor_original` sai nulo, `valor_aprovado` e `valor_recusado` saem 0.00 e a despesa não
contribui com valor monetário para nenhum total (conta apenas em `recusadas`). Um `valor` de
tamanho extremo, mesmo negativo, não é estorno e não entra em `total_estornos_ignorados`.

Se a entrada como um todo for ilegível, tiver um objeto com chave repetida (em qualquer
nível), não tiver `colaborador` como objeto, não tiver `colaborador.id` como texto (ausente,
`null` ou de outro tipo), não tiver `periodo` válido ou não tiver `despesas` como lista, o
sistema não produz resultado e informa o erro de forma legível. O `periodo` é válido quando
é um objeto JSON e `competencia` é texto no formato `AAAA-MM` com mês de calendário válido (01 a 12),
`inicio` e `fim` são datas válidas e `inicio` não é posterior a `fim` (`inicio` igual a `fim`
vale). A lista `despesas` pode estar vazia. Um arquivo de política ou de câmbio inválido, ou
inexistente, também não produz resultado (seção 4.3).
**Origem:** a política do RH não trata dados inválidos nem identificadores; AMB-018, AMB-020, AMB-021, AMB-022; política v4, AMB-029, AMB-036
**Aceite:**
- Despesa sem `valor`, com `valor` `null` ou com `valor` em texto (`"72.50"`): `recusada`, `DADOS_INVALIDOS`, `valor_original` nulo, `valor_aprovado` 0,00 e `valor_recusado` 0,00; os demais campos não lidos nulos; as outras despesas são calculadas normalmente.
- Entrada com essa despesa e `d-006`: `total_aprovado` 54,90, `total_recusado` 0,00, `aprovadas_integralmente` 1 e `recusadas` 1 (a despesa de valor ilegível não contribui com valor monetário).
- Despesa com valor 0,00: `recusada`, `DADOS_INVALIDOS`.
- Duas despesas com `id` `d-006`, a segunda com outro conteúdo: a primeira é calculada normalmente; a segunda é `recusada` com `DADOS_INVALIDOS` (id repetido); a saída tem uma entrada para cada uma, em ordem.
- Segunda despesa com `id` repetido e conteúdo idêntico ao da primeira: motivo `DADOS_INVALIDOS`, não `DUPLICATA`.
- Três despesas com o mesmo `id`: a primeira é calculada; a segunda e a terceira são recusadas por `id` repetido.
- Primeira ocorrência do `id` recusada por outro motivo: duas despesas com o `id` `d-008`, a primeira a do exemplo (15/04, fora do período) e a segunda de alimentação, 07/07, 20,00, com nota e dentro do período. A primeira é `recusada` com `FORA_DA_COMPETENCIA`; a segunda é `recusada` com `DADOS_INVALIDOS` por `id` repetido (a descrição cita a posição da primeira), aprovado 0,00 e sem consumir saldo. A recusa da primeira não libera o `id`.
- Despesa recusada por `id` repetido não consome saldo: a despesa seguinte do mesmo dia recebe o saldo como se ela não existisse.
- `colaborador` ausente, `null` ou que não seja objeto (texto, número, lista); `periodo` ausente, `null` ou que não seja objeto; `colaborador.id` ausente, `null` ou de outro tipo (por exemplo, número `417`): sem resultado, erro explicado. `colaborador.nome` e `colaborador.centro_custo` com qualquer tipo: entrada válida.
- `inicio` posterior a `fim`, ou arquivo com `despesas` ausente, `null` ou que não seja uma lista: sem resultado, erro explicado.
- Lista `despesas` vazia: `resultados` vazia; `quantidade_despesas`, `aprovadas_integralmente`, `aprovadas_parcialmente` e `recusadas` iguais a 0; `total_aprovado`, `total_recusado` e `total_estornos_ignorados` iguais a 0,00.
- `em_viagem` ausente: vale falso e a despesa é calculada normalmente; `em_viagem: null` ou `em_viagem: "true"`: `DADOS_INVALIDOS`.
- `descricao` ou `fornecedor` ausente: texto vazio, despesa calculada normalmente; presente como `null` ou como número: `DADOS_INVALIDOS`.
- `quantidade_diarias`: ver RN-003 (`2` vale; `2.0` e `null` em hospedagem invalidam a despesa).
- Objeto com chave repetida (por exemplo, dois `valor` na mesma despesa, mesmo com valores iguais, ou dois `id` em `colaborador`): sem resultado, erro explicado; o arquivo inteiro é rejeitado.
- `competencia` ausente, `null`, número, `2026-7`, `2026-13`, `2026-00` ou `julho de 2026`: sem resultado, erro explicado. `inicio` ou `fim` que não seja data válida (por exemplo, `2026-02-30`): sem resultado, erro explicado. `inicio` igual a `fim`: entrada válida.
- `valor` de 0,004 ou −0,004: arredonda para 0,00; despesa `recusada` por `DADOS_INVALIDOS` (ver RN-011).
- `valor` `1E999999999`, `-1E999999999`, `1E-999999999` ou `1E-2147483648` (números bem formados, de expoente extremo): `recusada`, `DADOS_INVALIDOS`, `valor_original` nulo, `valor_aprovado` 0,00 e `valor_recusado` 0,00; fora dos totais monetários e de `total_estornos_ignorados`; as outras despesas são calculadas normalmente e o arquivo não é rejeitado.
- Exatamente nos limites, o número é aceito como número comum: um `valor` inteiro de 1.000 dígitos; `1E999` (1.000 dígitos inteiros); `0.001E1000` (expoente +1000, valor de 998 dígitos inteiros); `1E-1000` (expoente −1000). Este último vale um número minúsculo, arredonda para 0,00 e a despesa é recusada por valor zero, com `valor_original` 0,00 (e não nulo).
- Imediatamente além dos limites: um `valor` inteiro de 1.001 dígitos; `1E1000` (1.001 dígitos inteiros); `1E-1001`; `1E1001`; um coeficiente de 1.001 dígitos com expoente 0 (por exemplo, `0.` seguido de 1.000 dígitos): `DADOS_INVALIDOS` com `valor_original` nulo.
- `quantidade_diarias` de tamanho extremo (por exemplo, `1E1001` ou um inteiro de 1.001 dígitos) em despesa de hospedagem: `DADOS_INVALIDOS`; na mesma despesa em alimentação, o campo é ignorado.
- Número mal formado em qualquer campo (`1E`, `1.`, `.5`, `01`, `+1`): arquivo ilegível, sem resultado; é diferente de um número bem formado de tamanho extremo, que invalida só a despesa.
- `moeda`: `"EUR"` e `"eur"` valem `EUR`; `"EU"`, `"EURO"`, `""`, `"E1R"`, número, `true` e `null`: `DADOS_INVALIDOS`; ausente: `BRL`.
- Arquivo de política ou de câmbio ilegível, com chave repetida, com `moeda_base` diferente de `BRL`, com `limite` negativo ou com três casas, com `periodicidade` fora de `dia`/`diaria`, com taxa zero, negativa ou de tamanho extremo, ou inexistente: sem resultado, erro explicado (seção 4.3).
- `colaborador.centro_custo` de qualquer tipo, sem arquivo de política: entrada válida e sem efeito; com arquivo de política, nunca invalida a entrada (RN-014).

### RN-013 — Integridade do resultado

**Regra:** O resultado contém uma entrada por despesa da entrada, na ordem do arquivo e
na mesma quantidade, mesmo para despesas inválidas ou com `id` repetido. Cada despesa não
aprovada integralmente tem exatamente um motivo; as aprovadas integralmente têm lista de
motivos vazia. Os totais são a soma dos resultados individuais, em reais. A mesma entrada,
com os mesmos arquivos de política e de câmbio, produz sempre exatamente o mesmo resultado.
**Origem:** necessidade de auditoria do resultado; AMB-019
**Aceite:**
- O número de itens em `resultados` é igual ao número de itens em `despesas`, e a posição de cada resultado corresponde à da despesa, inclusive em uma entrada com despesas inválidas e `id` repetido.
- Em todo resultado, `status = aprovada_integral` se e somente se `motivos` está vazia; nos demais, `motivos` tem exatamente um elemento.
- `aprovadas_integralmente + aprovadas_parcialmente + recusadas = quantidade_despesas`.
- `total_aprovado` é igual à soma de `valor_aprovado`; `total_recusado`, à soma de `valor_recusado`.
- Duas execuções com a mesma entrada produzem saídas idênticas.
- Exemplo oficial: 14 resultados, na ordem de `d-001` a `d-014`; 3 + 4 + 7 = 14.
- Lista `despesas` vazia: `resultados` vazia e todos os totais zerados (RN-012).
- Mesma entrada, mesmos arquivos de política e de câmbio: saídas idênticas byte a byte; sem arquivos, a saída é a da versão 1.4.

### RN-014 — Política por centro de custo

**Regra:** Os limites de cada categoria, a periodicidade deles, o limiar da nota fiscal (RN-005),
o acréscimo de viagem (RN-006) e o conjunto de categorias reembolsáveis (RN-009) vêm da **política
aplicada** ao arquivo de despesas, que é uma só para o arquivo inteiro (um colaborador, seção 3).
Sem arquivo de política, a política aplicada é a v3 embutida (seção 4.3). Com arquivo de política:
1. Se `colaborador.centro_custo` é um texto exatamente igual (a comparação distingue maiúsculas de
   minúsculas e não aparta espaços; AMB-024) a um centro cadastrado em
   `centros_custo`, aplica-se a tabela desse centro; cada categoria que ela não declara cai no
   `padrao` (AMB-025), e cada categoria que ela declara, inclusive com limite `0.00`, vale em lugar da do `padrao`.
2. Senão (centro não cadastrado, ausente, `null`, vazio ou que não seja texto), aplica-se o
   `padrao` inteiro (AMB-023, AMB-024), e o resultado traz o aviso `CENTRO_CUSTO_SEM_POLITICA` quando o arquivo
   de política tem ao menos um centro cadastrado. O acréscimo de viagem e o limiar de nota fiscal
   são únicos, do arquivo, e valem para todos os centros. Nenhum limite da v4 fica escrito no código:
   só a política v3 embutida.
**Origem:** comunicado do RH sobre a política v4, item A; AMB-023 a AMB-028, AMB-036, AMB-037
**Aceite:** (limites do `exemplos/envelope/politica-v4.json`)
- `CC-COMERCIAL`: alimentação de 95,00 no dia, com nota: recebe 90,00 e recusa 5,00 (limite 90,00); transporte de 150,00: integral.
- `CC-ENG-PLATAFORMA`: alimentação de 72,50: integral (limite 75,00); hospedagem: `CATEGORIA_NAO_REEMBOLSAVEL`.
- `CC-ADM`: alimentação de 50,00: recebe 45,00; hospedagem de 310,00 com nota (categoria que o centro não declara): cai no `padrao` e recebe 250,00.
- `CC-SUPORTE-N2` (não cadastrado): alimentação de 58,00: integral (limite 60,00); resultado com o aviso `CENTRO_CUSTO_SEM_POLITICA`.
- `colaborador` sem `centro_custo`, com `centro_custo` `null`, `""` ou `7`: política padrão e aviso. `cc-comercial` (caixa diferente): não é cadastrado, política padrão e aviso.
- Sem arquivo de política (exemplo oficial com `CC-ENG-PLATAFORMA` declarado): `centro_custo` é ignorado, política v3 embutida, nenhum aviso; os resultados são os da seção 7.1.
- Arquivo de política sem nenhum centro cadastrado: nunca emite o aviso.
- Mudar um valor do arquivo de política muda o resultado sem alterar o programa.

### RN-015 — Moeda e conversão para reais

**Regra:** Cada despesa tem uma moeda (`moeda`; ausente vale `BRL`, sem distinção de maiúsculas e
minúsculas). Os limites e os totais são sempre em reais. Despesa em `BRL` não é convertida. Em
outra moeda, depois de arredondar o `valor` a duas casas (RN-011) e de conferir que não é zero:
1. Procura-se no arquivo de câmbio a cotação dessa moeda **na data da despesa**; se não há cotação
   dessa moeda nessa data (fim de semana, feriado ou lacuna), vale a **mais recente anterior** a
   ela, de qualquer idade (AMB-030). A taxa é "reais por uma unidade da moeda" (AMB-032).
2. Se não existe nenhuma cotação da moeda em data igual ou anterior (a moeda não está no arquivo, ou só tem datas
   posteriores, ou não há arquivo de câmbio), a despesa é recusada com `COTACAO_INDISPONIVEL`
   (AMB-031): `valor_original` nulo, aprovado e recusado 0,00, fora dos totais monetários.
3. O valor em reais é o `valor` arredondado multiplicado pela taxa e arredondado de novo a duas casas (metade para cima, AMB-033).
   Se der 0,00, a despesa é `DADOS_INVALIDOS`. Esse valor em reais é, daí em diante, "o valor da despesa" para
   o estorno (RN-010), a competência não muda (RN-007, data da despesa), a nota fiscal (RN-005), a
   duplicata (que usa o valor na moeda, RN-008), os limites e o saldo (RN-001 a RN-004, RN-016) e os totais.
A conversão acontece no passo 1 da seção 8, depois do valor zero e antes do estorno (AMB-034). A
saída traz `moeda`, `valor_na_moeda`, `taxa_cambio` e `data_cotacao` só nas despesas de moeda
estrangeira (seção 4.2).
**Origem:** comunicado do RH sobre a política v4, item B; AMB-029 a AMB-035
**Aceite:** (cotações do `exemplos/envelope/cambio.json`)
- 22,00 `EUR` em 14/07 (EUR 5,93): 130,46 em reais, `taxa_cambio` 5.93, `data_cotacao` 2026-07-14, `valor_na_moeda` 22.00.
- 14,50 `EUR` em 15/07 (5,88): 85,26. 40,00 `USD` em 20/07 (5,50): 220,00. 12,00 `USD` em 21/07 (5,48): 65,76.
- 30,00 `EUR` em 18/07 (sábado, sem cotação): usa a de 17/07 (5,96): 178,80, `data_cotacao` 2026-07-17.
- 55,00 `GBP` em 21/07: não há `GBP` no arquivo: `recusada`, `COTACAO_INDISPONIVEL`, `valor_original` nulo, aprovado e recusado 0,00, `valor_na_moeda` 55.00, `taxa_cambio` e `data_cotacao` nulos.
- Despesa em `EUR` em 10/07 (antes da primeira cotação do arquivo): `COTACAO_INDISPONIVEL`.
- Despesa em `USD` em 31/07 (depois da última cotação, 28/07): usa a de 28/07 (5,51).
- Despesa sem `moeda`, ou com `moeda` `BRL` ou `brl`: nenhum campo de câmbio na saída; resultado igual ao da versão 1.4.
- Despesa em `EUR` sem arquivo de câmbio: `COTACAO_INDISPONIVEL`.
- A cotação escolhida é a da moeda da despesa: se 13/07 tem `USD` e `EUR`, e 14/07 só `USD`, uma despesa em `EUR` de 14/07 usa a de 13/07.
- Estorno de −10,00 `EUR` com taxa 5,00: `VALOR_NEGATIVO`, e `total_estornos_ignorados` recebe −50,00.
- O cálculo da conversão é decimal exato, sem erro de ponto flutuante: 14,50 × 5,88 dá exatamente 85,26.

### RN-016 — Representação

**Regra:** `representacao` é uma categoria que só existe na política que a declara com limite
maior que zero (no `exemplos/envelope/politica-v4.json`, só em `CC-COMERCIAL`, 300,00 por dia). Usa
exatamente o mecanismo do saldo diário da RN-001: um saldo por colaborador e por data, consumido
na ordem do arquivo pelas despesas elegíveis, aprovação parcial, `SALDO_DIARIO_ESGOTADO`, sem
acúmulo entre dias, saldo independente do das outras categorias (AMB-027). A ampliação de viagem
(RN-006), a nota fiscal (RN-005) e a consistência da condição de viagem (RN-006) valem como em
qualquer categoria. Onde a política não a declara, a categoria é recusada pela RN-009.
**Origem:** comunicado do RH sobre a política v4, item A; AMB-027
**Aceite:**
- `CC-COMERCIAL`, `representacao` de 340,00 com nota: recebe 300,00 e recusa 40,00 (`LIMITE_EXCEDIDO`, limite 300,00).
- Duas despesas de `representacao` de 200,00 no mesmo dia, fornecedores diferentes: 200,00 e 100,00.
- Com `em_viagem` verdadeiro nas duas: saldo 450,00 (300,00 × 1,50).
- `representacao` não consome o saldo de alimentação do mesmo dia.
- `CC-COMERCIAL`, `representacao` de 190,00 sem nota: recusada por `NOTA_FISCAL_AUSENTE`.
- `CC-ENG-PLATAFORMA`, `CC-ADM`, centro não cadastrado ou sem arquivo de política: `representacao` recusada por `CATEGORIA_NAO_REEMBOLSAVEL`.

---

## 6. Ambiguidades identificadas e decisões

> **Esta seção é o coração da spec e vale a maior parte dos 25 pontos do critério 1.**
> Uma ambiguidade que você resolveu no código sem registrar aqui conta como
> não resolvida.

Tipos: **U** = unidade de aplicação, **F** = fronteira, **D** = dado ausente.

### AMB-001 — A que se aplica o limite "por dia" (U)

**Texto original do RH:** "Alimentação tem limite de **R$ 60 por dia**." / "Transporte urbano tem limite de **R$ 80 por dia**."
**O que não está claro:** o limite vale por despesa (cada nota até 60) ou por dia (todas as notas do dia, somadas, até 60); e se por dia, por colaborador, por categoria ou por todas as categorias juntas.
**Decisão:** é um saldo diário por colaborador e por categoria: alimentação (60) e transporte (80) têm saldos independentes; todas as despesas elegíveis da mesma data o compartilham.
**Justificativa:** "por dia" descreve o orçamento da pessoa naquele dia; um limite por nota seria contornado dividindo a conta em várias notas.
**Regra afetada:** RN-001, RN-002 (casos `d-001`/`d-002`, `d-003`, `d-006`/`d-007`)

### AMB-002 — Quem consome o saldo quando várias despesas disputam o mesmo dia (U)

**Texto original do RH:** "Alimentação tem limite de R$ 60 por dia."
**O que não está claro:** havendo duas despesas no dia, qual recebe o saldo primeiro; se o saldo se divide fixamente entre almoço e jantar; se o saldo que sobra vai para o dia seguinte.
**Decisão:** consome-se na ordem em que as despesas aparecem no arquivo; não há divisão fixa por refeição; o saldo não utilizado não acumula.
**Justificativa:** a entrada não traz horário, então a ordem do arquivo é a única ordenação verificável; dividir por refeição criaria categorias que a política não cita.
**Regra afetada:** RN-001, RN-002

### AMB-003 — O que significa "reembolsadas parcialmente" (F)

**Texto original do RH:** "Despesas **acima do limite** são reembolsadas **parcialmente**."
**O que não está claro:** paga-se o limite e corta-se o excedente, ou recusa-se a despesa inteira.
**Decisão:** paga-se até o limite (ou saldo) disponível e recusa-se só o excedente.
**Justificativa:** é a leitura literal de "parcialmente"; recusar tudo faria o colaborador perder o valor que a própria política admite.
**Regra afetada:** RN-004

### AMB-004 — Quantas diárias tem uma despesa de hospedagem (D)

**Texto original do RH:** "Hospedagem tem limite de **R$ 250 por diária**."
**O que não está claro:** a entrada traz um valor total e nenhuma contagem de diárias; a quantidade aparece apenas em texto livre ("2 diarias", "3 noites"); o que fazer com o campo se vier em outra categoria; e se `2.0` conta como inteiro.
**Decisão:** o número de diárias vem de um campo opcional `quantidade_diarias` (inteiro positivo); ausente significa 1; a descrição nunca é lida para isso; em despesa de outra categoria, o campo é ignorado; o valor deve ser escrito como número inteiro, sem parte decimal nem expoente (`2.0` é inválido).
**Justificativa:** texto livre não é confiável nem verificável; assumir 1 diária nunca paga a mais do que foi declarado, e o campo oferece um caminho explícito de correção; o campo só tem significado em hospedagem, e recusar outras despesas por um campo irrelevante puniria o colaborador sem motivo. O formato inteiro é verificável sem interpretação: aceitar `2.0` exigiria decidir quando um número com parte decimal conta como inteiro, e recusar nunca paga a mais do que foi declarado.
**Regra afetada:** RN-003 (caso `d-010`: 250,00 no exemplo oficial, 480,00 se `quantidade_diarias = 2`)

### AMB-005 — Fronteira do "acima de R$ 100" e sobre que valor (F)

**Texto original do RH:** "Nota fiscal é obrigatória **acima de R$ 100**."
**O que não está claro:** se exatamente 100,00 exige nota; se o valor comparado é o da despesa ou o já limitado pelo teto de categoria; se é o valor informado ou o arredondado.
**Decisão:** exige-se nota apenas se o valor original (após arredondamento a duas casas, antes de qualquer limite) for estritamente maior que 100,00.
**Justificativa:** "acima de" em linguagem comum exclui o próprio valor; a exigência de comprovante depende do que foi gasto, não do que será pago; usar o valor arredondado mantém todas as regras operando sobre o mesmo valor em centavos.
**Regra afetada:** RN-005 (`d-003` = 100,00 e `d-004` = 100,01)

### AMB-006 — O que acontece quando falta a nota obrigatória (F)

**Texto original do RH:** "Nota fiscal é **obrigatória** acima de R$ 100."
**O que não está claro:** sem nota, perde-se a despesa inteira, ou só a parte acima de 100, ou nada.
**Decisão:** a despesa é recusada integralmente.
**Justificativa:** "obrigatória" significa que sem nota não há comprovação do gasto; pagar uma parte sem comprovante contradiria a obrigação.
**Regra afetada:** RN-005 (`d-004`, `d-013`)

### AMB-007 — Como saber se o colaborador está "em viagem" (D)

**Texto original do RH:** "Colaborador **em viagem** tem limites ampliados em 50%."
**O que não está claro:** o formato original não tem nenhum campo de viagem; viagem poderia ser deduzida de hospedagem, de palavras na descrição ou do fornecedor.
**Decisão:** a condição vem de um campo opcional `em_viagem` em cada despesa; ausente significa falso; nada é deduzido de outros dados.
**Justificativa:** deduzir viagem seria inventar um dado que não existe e não se verifica; o campo explícito faz quem conhece a condição declará-la, e o padrão falso nunca paga a mais sem declaração.
**Regra afetada:** RN-006 (no exemplo oficial a regra nunca é acionada; ver limitações, seção 9)

### AMB-008 — O que exatamente a ampliação de 50% amplia (U)

**Texto original do RH:** "Colaborador em viagem tem **limites ampliados em 50%**."
**O que não está claro:** quais valores são "limites": só os tetos de reembolso, ou também o limiar de R$ 100 da nota fiscal.
**Decisão:** ampliam-se os tetos de reembolso (alimentação 90, transporte 120, hospedagem 375 por diária); o limiar de nota fiscal não muda.
**Justificativa:** o limiar de nota é uma exigência de comprovação, não um limite de reembolso; manter o mesmo controle documental em qualquer contexto evita enfraquecê-lo justamente em despesas de viagem.
**Regra afetada:** RN-006, RN-005

### AMB-009 — Condição de viagem conflitante no mesmo dia e categoria (U)

**Texto original do RH:** "Colaborador em viagem tem limites ampliados em 50%."
**O que não está claro:** como o saldo compartilhado do dia (60 ou 90) se comporta se uma despesa diz que há viagem e outra, do mesmo dia e categoria, diz que não; e quais despesas formam esse grupo.
**Decisão:** o grupo é formado pelas despesas de mesma categoria e data que chegaram ao passo 5 da seção 8 (ou seja, ainda elegíveis), de qualquer categoria, inclusive hospedagem (D-004); se a condição de viagem divergir dentro do grupo, ele é recusado por inteiro com `VIAGEM_INCONSISTENTE` até a entrada ser corrigida.
**Justificativa:** não há como saber qual declaração está certa, e pagar qualquer uma seria apostar; recusar obriga a corrigir a fonte. Despesas já recusadas por outro motivo não participam do saldo e, portanto, não precisam concordar com ele. Na hospedagem não há saldo compartilhado (AMB-017), mas a regra vale do mesmo modo: o texto da política não faz exceção, e a condição de viagem declarada em duas hospedagens da mesma data que se contradizem tem o mesmo problema de não haver como saber qual está certa.
**Regra afetada:** RN-006

### AMB-010 — Que data e quais fronteiras definem a competência (F, D)

**Texto original do RH:** "Despesas devem ser **lançadas** dentro do período de competência."
**O que não está claro:** "lançadas" sugere data de lançamento, que a entrada não traz; se `inicio` e `fim` são inclusivos; o que vale se `competencia` e `inicio`/`fim` discordarem, e o que é discordar; e o que fazer se `competencia` for inválida.
**Decisão:** usa-se a data da despesa; `inicio` e `fim` são inclusivos e decidem a aceitação; `competencia` é rótulo. Há discordância quando `inicio` ou `fim` não pertencem ao mês de `competencia`; ela gera aviso e não bloqueia. Períodos que cobrem só parte do mês não geram aviso. `competencia` deve ser texto no formato `AAAA-MM` com mês de calendário válido; ausente, de outro tipo ou com mês inexistente (como `2026-13`), a entrada é rejeitada.
**Justificativa:** a data da despesa é o único dado disponível, e o último dia do período pertence ao período; o aviso informa sem bloquear, pois quem define a janela aceita são `inicio` e `fim`. Como `competencia` é obrigatória, um valor impossível de interpretar é erro de entrada, e não um rótulo a ignorar.
**Regra afetada:** RN-007 (`d-008`, `d-014`)

### AMB-011 — O que é "tratar" uma duplicata (U)

**Texto original do RH:** "**Duplicatas devem ser tratadas.**"
**O que não está claro:** o que caracteriza uma duplicata e qual tratamento é esperado (recusar, sinalizar, somar); como comparar os textos; e se a verificação ocorre antes ou depois da nota fiscal.
**Decisão:** duplicata é a repetição de data, categoria, fornecedor, descrição e valor, comparados assim: texto exato em fornecedor e descrição (ausente vale vazio), valor após arredondamento. A verificação ocorre depois da nota fiscal: só despesas que já passaram na nota concorrem a ser a primeira ocorrência. Mantém-se a primeira ocorrência do arquivo e recusam-se as seguintes sem consumir saldo.
**Justificativa:** o critério é verificável sem julgamento humano e a ordem do arquivo dá resultado determinístico. A nota vem antes para que uma despesa recusada por falta de comprovante não bloqueie outra ocorrência devidamente comprovada. O risco de duas despesas legítimas iguais ser recusada foi aceito e é declarado.
**Regra afetada:** RN-008 (`d-006`, `d-007`)

### AMB-012 — Variações de escrita e categorias fora da lista (F)

**Texto original do RH:** "Categorias **fora da política** não são reembolsáveis."
**O que não está claro:** se "ALIMENTACAO" é a mesma categoria que "alimentacao"; se `coworking` pode ser aproximado de outra categoria; se acentos e espaços também são ignorados.
**Decisão:** só diferenças de maiúsculas e minúsculas são ignoradas; nenhuma outra aproximação é feita; `coworking` e quaisquer outras categorias são recusadas.
**Justificativa:** a caixa é variação de digitação, não de significado; normalizar mais seria criar regras de equivalência que o RH não aprovou.
**Regra afetada:** RN-009 (`d-005`, `d-014`)

### AMB-013 — Valores negativos e estornos (D)

**Texto original do RH:** (a política não menciona estornos nem valores negativos)
**O que não está claro:** se um valor negativo deve ser ignorado, abatido do total do dia, do mês ou de uma despesa específica, ou tratado como erro; e como aparece nos totais.
**Decisão:** valores negativos são recusados, não compensam nada, têm aprovado e recusado iguais a zero, e seu valor é reportado no total de estornos ignorados.
**Justificativa:** sem vínculo com a despesa original, qualquer compensação seria arbitrária; um valor negativo não é pedido de reembolso; o total à parte mantém a conciliação (aprovado + recusado = soma dos valores positivos) sem esconder o estorno.
**Regra afetada:** RN-010 (`d-009`)

### AMB-014 — Casas decimais e arredondamento (F)

**Texto original do RH:** (a política não menciona arredondamento)
**O que não está claro:** o que fazer com valor de três casas, e se o arredondamento é do valor de entrada ou do resultado; e para que lado vai o empate em valores negativos.
**Decisão:** arredonda-se o valor de entrada para duas casas, metade para cima, antes de qualquer regra; os resultados já saem com duas casas. Em valores negativos, o arredondamento vale sobre o valor absoluto: o empate se afasta do zero (−0,005 vira −0,01).
**Justificativa:** dinheiro tem centavos e a convenção comercial é metade para cima; arredondar na entrada faz todas as regras operarem sobre o mesmo valor. Um único sentido de arredondamento (pelo valor absoluto) vale para positivos e negativos.
**Regra afetada:** RN-011, RN-005 (`d-011`)

### AMB-015 — Ordem entre as regras (F)

**Texto original do RH:** (a política não define precedência entre regras)
**O que não está claro:** quando mais de uma regra atinge a mesma despesa, qual vale primeiro (por exemplo, `d-004` tem 100,01, passa do limite de 80 e está sem nota).
**Decisão:** vale a ordem da seção 8: validação, competência e categoria, nota fiscal, duplicatas, viagem e limite, saldo. Despesa recusada em qualquer passo não consome saldo.
**Justificativa:** a ordem muda o resultado (nota antes do limite recusa `d-004`; limite antes da nota pagaria 80,00); a nota antes das duplicatas evita que a falta de comprovante de uma ocorrência impeça a avaliação de outra comprovada; recusadas não consomem saldo para não prejudicar despesas válidas do mesmo dia.
**Regra afetada:** seção 8, todas as RN

### AMB-016 — Dia da semana, plantão e contexto da refeição (D)

**Texto original do RH:** (a política não menciona fim de semana, plantão nem acompanhantes)
**O que não está claro:** se `d-012` ("sábado - plantão"), `d-001` ("com cliente") ou `d-011` ("café da manhã hotel") têm tratamento especial.
**Decisão:** não há tratamento especial: descrição e fornecedor não alteram nenhuma regra, exceto a comparação de duplicatas.
**Justificativa:** criar exceção inventaria uma regra que o RH não escreveu; o limite aplica-se igual a qualquer dia e a qualquer refeição.
**Regra afetada:** RN-001, RN-008 (`d-001`, `d-011`, `d-012`)

### AMB-017 — Limite de hospedagem por despesa ou por dia (U)

**Texto original do RH:** "Hospedagem tem limite de R$ 250 **por diária**."
**O que não está claro:** se duas despesas de hospedagem na mesma data compartilham um saldo, como na alimentação.
**Decisão:** cada despesa é avaliada sozinha contra 250 × `quantidade_diarias` (375 × se em viagem); não há saldo compartilhado.
**Justificativa:** a política usa "por diária", não "por dia", e o dado não permite saber se duas despesas cobrem a mesma noite.
**Regra afetada:** RN-003

### AMB-018 — Entrada inválida e `id` repetido (D)

**Texto original do RH:** (a política não trata dados inválidos nem identificadores de despesa)
**O que não está claro:** o que fazer com uma despesa de dados faltantes ou malformados, com valor zero, ou com `id` já usado; e se um erro numa despesa deve derrubar o cálculo inteiro; e o que fazer com chave repetida no mesmo objeto e com lista de despesas vazia.
**Decisão:** despesa inválida é recusada com `DADOS_INVALIDOS` sem impedir as demais; valor zero é inválido; em `id` repetido, a primeira ocorrência é preservada e as seguintes são recusadas, mantendo-se uma entrada de resultado para cada item do arquivo; arquivo ilegível ou sem os campos obrigatórios de colaborador, período ou lista de despesas produz erro e nenhum resultado; um objeto com chave repetida invalida o arquivo inteiro; a lista `despesas` vazia é válida e produz um resultado vazio.
**Justificativa:** um erro em um item não deve impedir o reembolso dos demais; o `id` é a referência pela qual o colaborador e o financeiro identificam a despesa, e escolher a primeira ocorrência pela ordem do arquivo é determinístico e coerente com as demais regras. O `id` repetido é tratado como dado inválido, e não como duplicata, porque independe do conteúdo. Chave repetida torna ambíguo qual valor vale, e resolvê-la em silêncio esconderia o conflito; uma lista vazia é entrada legítima (um período sem despesas) e produz um resultado vazio coerente.
**Regra afetada:** RN-012, RN-013

### AMB-019 — Quantos motivos informar (F)

**Texto original do RH:** (a política não define como justificar uma recusa)
**O que não está claro:** quando mais de uma regra impediria o reembolso (por exemplo, fora do período e sem nota), se o resultado lista todos os motivos ou só um.
**Decisão:** informa-se exatamente um motivo: o primeiro impedimento na ordem da seção 8; os passos seguintes não são avaliados para aquela despesa.
**Justificativa:** a ordem explícita torna o motivo previsível e verificável; avaliar todas as regras exigiria decidir o efeito de regras que, pela ordem, nem se aplicam à despesa já recusada.
**Regra afetada:** RN-013, seção 8

### AMB-020 — Despesa cujo valor não pôde ser lido (D)

**Texto original do RH:** (a política não trata dados ilegíveis)
**O que não está claro:** quando o `valor` está ausente, é `null` ou não é número, o que sai em `valor_aprovado` e `valor_recusado` (nulo ou zero) e se a despesa afeta os totais.
**Decisão:** `valor_original` sai nulo; `valor_aprovado` e `valor_recusado` saem 0.00; a despesa é recusada com `DADOS_INVALIDOS`, conta em `recusadas` e não contribui com valor monetário para nenhum total.
**Justificativa:** nada pode ser aprovado sobre um valor desconhecido; manter os dois campos sempre numéricos faz os totais somarem sem tratar nulos, e o `valor_original` nulo já distingue "valor não lido" de "nada a recusar".
**Regra afetada:** RN-012, RN-013

### AMB-021 — Campos opcionais ausentes, nulos ou com tipo incorreto (D)

**Texto original do RH:** (a política não trata o formato dos dados)
**O que não está claro:** se `"em_viagem": null` é o mesmo que não informar o campo; o que fazer com uma `descricao` ou um `fornecedor` que não seja texto.
**Decisão:** nos campos opcionais da despesa, a ausência da chave usa o padrão definido; um campo presente com tipo incorreto, ou com `null`, invalida a despesa. Vale para `descricao`, `fornecedor`, `em_viagem` e, em despesa de hospedagem, `quantidade_diarias`. `colaborador.nome` e `colaborador.centro_custo` não são validados.
**Justificativa:** uma regra só e verificável: apenas a ausência da chave autoriza o padrão; tratar um dado presente e errado como ausente pagaria a mais ou a menos sem aviso.
**Regra afetada:** RN-003, RN-006, RN-012

### AMB-022 — Número de tamanho extremo (D)

**Texto original do RH:** (a política não trata o formato dos dados)
**O que não está claro:** o que fazer com um número bem formado, mas absurdamente grande ou de expoente gigantesco (por exemplo, `1E999999999`), que não tem valor monetário plausível e cujo arredondamento ou cálculo pode falhar ou esgotar a memória do computador; e se isso derruba o arquivo ou só a despesa.
**Decisão:** três limites de segurança, conferidos sobre o número como foi escrito e antes de qualquer arredondamento: no máximo 1.000 dígitos no coeficiente, expoente escrito entre −1.000 e +1.000, e no máximo 1.000 dígitos na parte inteira do valor. Passar de qualquer um deles torna o número "de tamanho extremo"; em `valor` (e em `quantidade_diarias` de hospedagem) a despesa é recusada com `DADOS_INVALIDOS` e `valor_original` nulo, como valor não lido; as demais despesas seguem. O arquivo só é rejeitado por número de sintaxe malformada.
**Justificativa:** nenhuma despesa real chega perto desses tamanhos (um valor de 1.000 dígitos excede qualquer quantia existente); a despesa inválida segue o princípio de que um erro em um item não derruba os demais (AMB-018), e o `valor_original` nulo mantém a mesma leitura de "valor não lido" da AMB-020. Rejeitar o arquivo inteiro puniria as despesas válidas, e deixar o programa falhar sem regra tornaria o resultado imprevisível.
**Regra afetada:** RN-012, RN-013, seção 4.1

### Ambiguidades da política v4 (versão 2.0; AMB-023 a AMB-039, decididas em D-005 e D-006)

**Atualização das decisões anteriores.** Os números das decisões AMB-001, AMB-002 (60 e 80),
AMB-004 e AMB-017 (250), AMB-005 e AMB-008 (100,00 e 50%) são os da **política padrão**; com
arquivo de política valem os da tabela do centro de custo (RN-014). A AMB-012 (categorias) passa a
valer sobre o conjunto de categorias da política aplicada (RN-009). A AMB-014 (arredondamento)
ganha o segundo arredondamento da conversão (AMB-033). Nenhuma outra parte dessas decisões muda.

### AMB-023 — Centro de custo que não está na tabela (D)

**Texto original do RH:** "Alguns centros de custo não têm entrada na tabela. Nesse caso, aplica-se a política padrão."
**O que não está claro:** o que "política padrão" inclui (só os limites ou também o limiar e o acréscimo de viagem), se o resultado deve avisar e como.
**Decisão:** aplica-se o bloco `padrao` inteiro do arquivo (limites, limiar e acréscimo de viagem, que já são únicos do arquivo), e o resultado traz o aviso `CENTRO_CUSTO_SEM_POLITICA`, desde que o arquivo tenha ao menos um centro cadastrado.
**Justificativa:** o RH mandou aplicar o padrão, então não se recusa nada; o aviso torna visível que a tabela do centro não existia, porque pagar pelo padrão em silêncio esconde um cadastro que pode estar faltando. Sem centros cadastrados o aviso seria sempre verdadeiro e inútil, e quebraria o exemplo oficial.
**Regra afetada:** RN-014

### AMB-024 — Centro de custo ausente, inválido ou escrito de outro jeito (D, F)

**Texto original do RH:** (o comunicado não trata o centro de custo da entrada)
**O que não está claro:** o que fazer com `centro_custo` ausente, `null`, vazio, de tipo errado ou com caixa diferente (`cc-comercial`).
**Decisão:** ausente, `null`, vazio (ou só espaços) ou de tipo errado valem "não informado": política padrão e o mesmo aviso, sem invalidar a entrada. A comparação com os centros cadastrados é exata, sem tratar caixa nem espaços.
**Justificativa:** a spec 1.4 já dizia que `centro_custo` de qualquer tipo não invalida a entrada (D-002); manter isso preserva a compatibilidade. O centro de custo é um identificador de sistema, e não texto digitado como a categoria (AMB-012), então aproximá-lo poderia aplicar a tabela de outro centro.
**Regra afetada:** RN-014, RN-012

### AMB-025 — Categoria que a tabela do centro de custo não declara (D)

**Texto original do RH:** "`CC-ENG-PLATAFORMA` não reembolsa hospedagem de forma alguma." / "Alguns centros de custo não têm entrada na tabela."
**O que não está claro:** `CC-ADM` não tem `hospedagem`; ela cai no padrão (250,00) ou não é reembolsável?
**Decisão:** a categoria que o centro não declara cai no `padrao`; só o limite `0.00` explícito a torna não reembolsável.
**Justificativa:** o financeiro escreveu `0.00` com a observação "nao reembolsavel" para negar a hospedagem de `CC-ENG-PLATAFORMA`, o que mostra que a ausência não nega. Com a leitura contrária, a omissão de uma categoria por esquecimento deixaria o colaborador sem reembolso em silêncio. Por consequência, `representacao`, que não está no `padrao`, continua não reembolsável fora de `CC-COMERCIAL`. **Decisão a confirmar com o financeiro.**
**Regra afetada:** RN-014, RN-009

### AMB-026 — Limite 0,00 e "não reembolsável de forma alguma" (F)

**Texto original do RH:** "`CC-ENG-PLATAFORMA` não reembolsa `hospedagem` de forma alguma."
**O que não está claro:** o motivo da recusa, o momento dela e o `limite_aplicado`.
**Decisão:** a categoria com limite `0.00` é tratada como categoria fora da política: `CATEGORIA_NAO_REEMBOLSAVEL`, no passo 2 da seção 8, com `limite_aplicado` nulo.
**Justificativa:** é o significado literal de "não reembolsa" e reaproveita o código existente (AMB-012); recusar já no passo 2 faz o motivo ser "não reembolsável" e não "falta nota" quando as duas coisas ocorrem, que é o mais útil. Nenhum limite aplicado existe para uma categoria que não paga.
**Regra afetada:** RN-009, RN-014

### AMB-027 — Como funciona a nova categoria `representacao` (U)

**Texto original do RH:** "`CC-COMERCIAL` tem uma categoria nova, `representacao`, ... limite de R$ 300 por dia."
**O que não está claro:** se o limite é saldo diário compartilhado ou por despesa, se a ampliação de viagem vale, se a nota fiscal se aplica, e o que acontece fora de `CC-COMERCIAL`.
**Decisão:** saldo diário compartilhado por data, como alimentação (a `periodicidade` do arquivo é `dia`); ampliação de viagem e nota fiscal valem como em qualquer categoria; onde a política não declara a categoria, vale a RN-009.
**Justificativa:** "por dia" já tem decisão (AMB-001) e o arquivo usa a mesma periodicidade da alimentação; criar um mecanismo próprio seria inventar uma regra que o RH não escreveu, e liberar nota ou viagem só para ela abriria uma exceção sem texto que a sustente.
**Regra afetada:** RN-016, RN-006, RN-005

### AMB-028 — `periodicidade` como dado do arquivo (U)

**Texto original do RH:** (o arquivo traz `"periodicidade": "dia"` e `"diaria"`)
**O que não está claro:** o que cada valor significa, e o que fazer com outro valor ou com combinação estranha.
**Decisão:** `dia` = saldo diário compartilhado por data; `diaria` = limite por despesa multiplicado por `quantidade_diarias`. `hospedagem` deve ser `diaria` e toda outra categoria `dia`; qualquer outra coisa torna o arquivo de política inválido.
**Justificativa:** são os dois modos que a v3 já tinha (AMB-001, AMB-017); `quantidade_diarias` só é lida em hospedagem (AMB-004), então outra combinação não teria como funcionar. Arquivo inválido é preferível a pagar por palpite.
**Regra afetada:** RN-001, RN-002, RN-003, RN-016, seção 4.3

### AMB-029 — Moeda ausente, `BRL`, escrita diferente e desconhecida (D, F)

**Texto original do RH:** "A entrada agora pode trazer um campo `moeda` (ISO 4217). Quando ausente, assume-se `BRL`."
**O que não está claro:** `eur` é `EUR`? E `""`, `null`, número, `XYZ`? E `BRL` explícito?
**Decisão:** ausente vale `BRL`; presente, tem de ser texto de exatamente três letras ASCII (`A` a `Z`), sem distinção de caixa (normalizada para maiúsculas); qualquer outra coisa (inclusive `null`) é `DADOS_INVALIDOS`; `BRL` não consulta tabela. Três letras que o arquivo de câmbio não conhece são moeda sem cotação (AMB-031), não dado inválido; o sistema não mantém lista ISO 4217.
**Justificativa:** apenas a ausência da chave autoriza o padrão (AMB-021); a caixa é variação de digitação (AMB-012). Conferir contra uma lista ISO fixa obrigaria o sistema a mantê-la, e o arquivo de câmbio já diz o que se pode converter.
**Regra afetada:** RN-015, RN-012

### AMB-030 — Taxa para uma data sem cotação (D)

**Texto original do RH:** "A conversão usa a taxa da data da despesa, não a taxa de hoje."
**O que não está claro:** o arquivo de câmbio diz "Cotações publicadas apenas em dias úteis bancários"; o que vale para um sábado, um domingo, um feriado ou uma data fora da tabela.
**Decisão:** vale a cotação mais recente em data igual ou anterior à da despesa, para a moeda dela, de qualquer idade; sem cotação igual ou anterior, `COTACAO_INDISPONIVEL`. A data usada sai em `data_cotacao`.
**Justificativa:** é a convenção do mercado para dias sem pregão (vale a última cotação publicada) e a leitura natural de "a taxa da data". Usar a seguinte seria usar uma taxa futura, que a despesa nem existia para conhecer; recusar penalizaria todo gasto de fim de semana. Não há teto de idade porque o RH não pediu um (limitação conhecida: uma lacuna longa no arquivo de câmbio usa uma taxa velha, e `data_cotacao` torna isso visível).
**Regra afetada:** RN-015

### AMB-031 — Moeda sem nenhuma cotação utilizável (D)

**Texto original do RH:** (o envelope tem uma despesa em `GBP` e o arquivo de câmbio só tem `USD` e `EUR`)
**O que não está claro:** que motivo dar à recusa: dado inválido ou outro.
**Decisão:** código novo `COTACAO_INDISPONIVEL`; a despesa é recusada com `valor_original` nulo, aprovado e recusado 0,00, fora dos totais monetários.
**Justificativa:** a despesa não está errada: falta uma informação que o financeiro mantém, e a correção está no arquivo de câmbio, não na entrada. Reusar `DADOS_INVALIDOS` esconderia essa diferença, e o valor em reais é realmente desconhecido (como na AMB-020). **Decisão contrária à D-001, que preferiu reaproveitar código; aqui o público que corrige é outro.**
**Regra afetada:** RN-015, seção 4.2

### AMB-032 — O que significa a taxa do arquivo de câmbio (D)

**Texto original do RH:** (o arquivo traz `"moeda_base": "BRL"`, `"USD": 5.42` e "PTAX de fechamento")
**O que não está claro:** se 5,42 são reais por dólar ou dólares por real, e quantas casas a taxa pode ter.
**Decisão:** reais por uma unidade da moeda (`valor em reais = valor × taxa`); `moeda_base` deve ser `BRL`; a taxa é um número maior que zero lido pelo texto, sem `double`.
**Justificativa:** é a leitura do PTAX e a única coerente com taxas perto de 5 para moedas mais fortes que o real; o arquivo não diz o sentido, então a decisão fica registrada.
**Regra afetada:** RN-015, seção 4.3

### AMB-033 — Arredondamento da conversão (F)

**Texto original do RH:** (nada sobre arredondamento de conversão)
**O que não está claro:** arredonda-se só o resultado ou também o valor antes de converter.
**Decisão:** dois arredondamentos, ambos a duas casas e metade para cima: o `valor` na moeda da despesa (RN-011) e o produto pela taxa.
**Justificativa:** a RN-011 manda arredondar o valor da entrada antes de qualquer outra regra; o valor em reais tem de ter centavos exatos, como todo valor da saída. O resultado é determinístico e confere com o cálculo decimal exato (sem `double`).
**Regra afetada:** RN-011, RN-015

### AMB-034 — Quando a conversão ocorre e em que base valem as regras (U)

**Texto original do RH:** "Os limites da política são sempre em BRL. Uma despesa em EUR é convertida antes de ser comparada ao limite."
**O que não está claro:** em que base valem a nota fiscal, a duplicata e o estorno, e em que passo da ordem a conversão entra.
**Decisão:** a conversão ocorre no passo 1, depois do valor zero e antes do estorno. Nota fiscal, estorno, limites, saldos e totais usam o valor em reais. A duplicata compara moeda e valor na moeda da despesa. A recusa por `COTACAO_INDISPONIVEL` vale como recusa do passo 1.
**Justificativa:** o limiar de nota é um valor em reais (política em BRL) e precisa de um comprovante pelo que a despesa vale, não pelo número escrito (40,00 `USD` valem 220,00). Duplicata é "o mesmo gasto lançado duas vezes", e o gasto é o valor na moeda original; duas conversões de taxas diferentes de um mesmo gasto não devem escapar da regra.
**Regra afetada:** RN-005, RN-008, RN-010, RN-015, seção 8

### AMB-035 — O que a saída mostra de uma despesa em moeda estrangeira (D)

**Texto original do RH:** (nada sobre a saída)
**O que não está claro:** em que moeda saem `valor_original`, `valor_aprovado` e `valor_recusado`, e onde ficam a moeda e a taxa.
**Decisão:** os três campos saem em reais; despesa de moeda estrangeira traz também `moeda`, `valor_na_moeda`, `taxa_cambio` e `data_cotacao`. Despesa em `BRL`, ou com `moeda` inválida, não traz esses campos, para a saída da versão 1.4 não mudar. Despesa de moeda estrangeira recusada antes de a conversão terminar tem `valor_original` nulo (valor em reais desconhecido), aprovado e recusado 0,00; isso vale para o valor zero (o passo vem antes da conversão), para a falta de cotação e para a conversão que dá 0,00 (`DADOS_INVALIDOS`, recusa do próprio passo da conversão). Nesses três casos saem `moeda` e `valor_na_moeda` (nulo só se o valor não foi lido), e `taxa_cambio` e `data_cotacao` saem nulos mesmo quando a taxa chegou a ser achada: não houve conversão válida. Diferente do valor zero em `BRL`, que sai com `valor_original` 0,00 (RN-012): ali o valor em reais é o próprio número escrito; aqui 0,00 seria um resíduo de arredondamento, não um valor da despesa.
**Justificativa:** `aprovado + recusado = original` e os totais só fazem sentido em uma única moeda; os campos extras permitem conferir a conta; não mudar a saída das despesas em reais protege o exemplo oficial e quem já consome o arquivo.
**Regra afetada:** seção 4.2, RN-013, RN-015

### AMB-036 — De onde vêm a política e o câmbio, e o que acontece se faltarem (D)

**Texto original do RH:** "O motor precisa ler a política de fora, não de dentro do código."
**O que não está claro:** como o motor recebe os arquivos, se eles são obrigatórios e o que fazer com arquivo inválido.
**Decisão:** dois argumentos opcionais da linha de comando (`--politica` e `--cambio`). Sem `--politica`, vale a política v3 embutida (o `padrao` do arquivo v4); sem `--cambio`, só `BRL`. Arquivo inexistente, ilegível ou inválido: sem resultado, erro explicado (como a entrada inválida, código de saída 1).
**Justificativa:** manter os dois argumentos opcionais preserva o contrato do Desafio 1 (`calcular --input --output`) e todos os resultados da 1.4; quem quer a v4 informa os arquivos, e nenhum limite da v4 fica no código.
**Regra afetada:** seção 4.3, RN-012, RN-014

### AMB-037 — O exemplo oficial declara `CC-ENG-PLATAFORMA` (D)

**Texto original do RH:** (o `exemplos/despesas-exemplo.json` traz `"centro_custo": "CC-ENG-PLATAFORMA"`)
**O que não está claro:** o que vale para o exemplo oficial agora que existe uma tabela v4 para esse centro.
**Decisão:** a seção 7.1 continua valendo **sem arquivo de política**, com a política v3 embutida (o centro de custo é ignorado). A seção 7.3 traz o mesmo arquivo com `exemplos/envelope/politica-v4.json`, com resultados diferentes, escritos à mão.
**Justificativa:** o exemplo é do formato original, que não tinha centro de custo com significado; as duas leituras convivem porque a política é opcional (AMB-036), e nenhum resultado do Desafio 1 precisa ser alterado.
**Regra afetada:** seção 7.1, seção 7.3, seção 9

### AMB-038 — `vigencia` (D)

**Texto original do RH:** "Vigência imediata, retroativa à competência atual." / `"vigencia": "2026-07-01"`
**O que não está claro:** se a vigência decide qual política vale para uma despesa ou competência.
**Decisão:** é informativa: o campo é lido e validado (data válida), e não altera nenhum cálculo.
**Justificativa:** o comunicado já diz que vale para a competência atual, e o arquivo é o da política vigente; aplicar efeito por data exigiria política de várias vigências, que o RH não pediu.
**Regra afetada:** seção 4.3

### AMB-039 — "Inteiro" e "duas casas" nos arquivos de política (D)

**Texto original do RH:** `"acrescimo_em_viagem_percentual": 50`, `"limite": 60.00`
**O que não está claro:** se `50.0` vale como inteiro e se `60.000` tem "no máximo duas casas".
**Decisão:** vale o texto escrito, como na RN-003 (AMB-004): o percentual precisa ser escrito como inteiro (sem ponto nem expoente); `limite` e `nota_fiscal_obrigatoria_acima_de` não podem ser escritos com mais de duas casas decimais. Escritos como `60`, `60.5` e `60.00` valem.
**Justificativa:** um critério só para o sistema inteiro; rejeitar é o lado seguro, porque o arquivo diz quanto se paga e um erro de digitação não deve passar calado.
**Regra afetada:** seção 4.3

---

## 7. Casos de borda

### 7.1 Os 14 itens do exemplo oficial

Todos processados com o arquivo como está (sem `em_viagem` nem `quantidade_diarias`) e **sem
arquivo de política nem de câmbio** (política v3 embutida; `centro_custo` ignorado, AMB-037). O
mesmo arquivo com a política v4 está na seção 7.3.

| Caso | Entrada | Comportamento esperado | Regra |
|---|---|---|---|
| d-001 | alimentação, 03/07, 72,50, com nota | `aprovada_parcial`: aprovado 60,00, recusado 12,50, `LIMITE_EXCEDIDO`; consome todo o saldo do dia | RN-001, RN-004 |
| d-002 | alimentação, 03/07, 38,00, com nota | `recusada`: aprovado 0,00, `SALDO_DIARIO_ESGOTADO` | RN-001, RN-004 |
| d-003 | transporte, 06/07, 100,00, sem nota | Nota não exigida (não é maior que 100). `aprovada_parcial`: aprovado 80,00, recusado 20,00 | RN-002, RN-005 |
| d-004 | transporte, 06/07, 100,01, sem nota | `recusada`: `NOTA_FISCAL_AUSENTE`, aprovado 0,00 | RN-005 |
| d-005 | coworking, 07/07, 89,00, com nota | `recusada`: `CATEGORIA_NAO_REEMBOLSAVEL`, aprovado 0,00 | RN-009 |
| d-006 | alimentação, 09/07, 54,90, com nota | `aprovada_integral`: 54,90; saldo restante do dia 5,10 | RN-001 |
| d-007 | idêntica a d-006 | Passa na nota (54,90 não exige); `recusada`: `DUPLICATA` (de d-006), aprovado 0,00; não consome saldo | RN-008 |
| d-008 | alimentação, 15/04, 41,00, com nota | `recusada`: `FORA_DA_COMPETENCIA`, aprovado 0,00 | RN-007 |
| d-009 | transporte, 11/07, −45,00, sem nota | `recusada`: `VALOR_NEGATIVO`; aprovado 0,00, recusado 0,00; entra em `total_estornos_ignorados` | RN-010 |
| d-010 | hospedagem, 14/07, 480,00, com nota | Nota exigida e presente. Sem `quantidade_diarias`, uma diária. `aprovada_parcial`: aprovado 250,00, recusado 230,00 | RN-003, RN-005 |
| d-011 | alimentação, 15/07, 33,333, com nota | Valor vira 33,33. `aprovada_integral`: 33,33 | RN-011, RN-001 |
| d-012 | alimentação, 18/07 (sábado, "plantão"), 47,20, com nota | `aprovada_integral`: 47,20; sem tratamento especial | RN-001, AMB-016 |
| d-013 | hospedagem, 22/07, 690,00, sem nota | `recusada`: `NOTA_FISCAL_AUSENTE`, aprovado 0,00 | RN-005 |
| d-014 | `ALIMENTACAO`, 31/07, 61,00, com nota | Categoria normalizada; 31/07 é aceita. `aprovada_parcial`: aprovado 60,00, recusado 1,00 | RN-009, RN-007, RN-004 |

Os 14 `id` do exemplo são distintos, então a verificação de `id` repetido não atua.

**Totais esperados para o exemplo oficial:** 14 despesas; 3 `aprovada_integral`
(d-006, d-011, d-012), 4 `aprovada_parcial` (d-001, d-003, d-010, d-014) e 7 `recusada`
(d-002, d-004, d-005, d-007, d-008, d-009, d-013); `total_aprovado` = 585,43;
`total_recusado` = 1276,41; `total_estornos_ignorados` = −45,00; sem avisos. A soma
dos valores positivos da entrada, já arredondados, é 1861,84 = 585,43 + 1276,41.

### 7.2 Variações dos itens reais

| Caso | Entrada | Comportamento esperado | Regra |
|---|---|---|---|
| d-001/d-002 com ordem trocada | d-002 aparece antes de d-001 | d-002 recebe 38,00; d-001 recebe 22,00 | RN-001 |
| d-001/d-002 em viagem | `em_viagem` verdadeiro em ambas | d-001 recebe 72,50; d-002 recebe 17,50 | RN-006 |
| d-001/d-002 conflito de viagem | verdadeiro em uma, ausente na outra | Ambas `recusada`, `VIAGEM_INCONSISTENTE` | RN-006 |
| Hospedagens do mesmo dia em conflito de viagem | duas hospedagens da mesma data, `em_viagem` verdadeiro em uma e ausente na outra | Ambas `recusada`, `VIAGEM_INCONSISTENTE`, 0,00 cada | RN-006, AMB-009 |
| d-014 em viagem | `em_viagem` verdadeiro | `aprovada_integral`: 61,00 | RN-006 |
| d-003/d-004 em viagem | `em_viagem` verdadeiro em ambas | d-003 recebe 100,00 (limite 120); d-004 continua recusada por nota | RN-006, RN-005 |
| d-010 com 2 diárias | `quantidade_diarias = 2` | `aprovada_integral`: 480,00 | RN-003 |
| d-010 com 2 diárias em viagem | `quantidade_diarias = 2`, `em_viagem` verdadeiro | Limite 750,00; `aprovada_integral`: 480,00 | RN-003, RN-006 |
| d-010 com 1 diária em viagem | `em_viagem` verdadeiro | Limite 375,00; aprovado 375,00, recusado 105,00 | RN-006 |
| d-010 com quantidade inválida | `quantidade_diarias = 0` | `recusada`, `DADOS_INVALIDOS` | RN-012 |
| `quantidade_diarias` em alimentação | `quantidade_diarias = 5` em d-014 | Ignorada; recebe 60,00 | RN-003 |
| d-011 com valor 33,335 | | Vira 33,34 | RN-011 |
| Valor 100,004 / 100,005 sem nota | transporte | 100,004 vira 100,00: sem exigência de nota. 100,005 vira 100,01: exige nota e é recusada | RN-005, RN-011 |
| d-007 com fornecedor diferente | | Não é duplicata; recebe o saldo restante de 5,10 | RN-008 |
| Terceira ocorrência idêntica a d-006 | | Também recusada como `DUPLICATA` de d-006 | RN-008 |
| Duas cópias de d-004, primeira sem nota, segunda com nota | dia sem outras despesas de transporte | Primeira: `NOTA_FISCAL_AUSENTE`. Segunda: não é duplicata; recebe 80,00 | RN-008, RN-005 |
| Duas cópias de d-004, primeira com nota, segunda sem nota | dia sem outras despesas de transporte | Primeira recebe 80,00. Segunda: `NOTA_FISCAL_AUSENTE` (não `DUPLICATA`) | RN-008, RN-005 |
| Dois itens com o mesmo `id` `d-006` e conteúdo diferente | | Primeiro calculado normalmente; segundo `recusada`, `DADOS_INVALIDOS` (id repetido); duas entradas na saída | RN-012, RN-013 |
| d-007 com `id` `d-006` (conteúdo idêntico) | | `recusada`, `DADOS_INVALIDOS` (id repetido), não `DUPLICATA` | RN-012 |
| Três itens com o mesmo `id` | | Primeiro calculado; segundo e terceiro `DADOS_INVALIDOS` | RN-012 |
| Primeira ocorrência do `id` recusada por outro motivo | d-008 (15/04, fora do período) seguida de outra despesa com `id` `d-008`, 07/07, dentro do período | Primeira: `FORA_DA_COMPETENCIA`. Segunda: `DADOS_INVALIDOS` por `id` repetido; a recusa da primeira não libera o `id` | RN-012 |
| Despesa em 01/07 e em 30/06 | alimentação | 01/07 é aceita; 30/06 é recusada | RN-007 |
| Despesa em 31/07 e em 01/08 | alimentação | 31/07 é aceita; 01/08 é recusada | RN-007 |
| Categoria `Alimentacao` | | Tratada como `alimentacao` | RN-009 |
| Categoria `alimentação` (acento) | | `recusada`, `CATEGORIA_NAO_REEMBOLSAVEL` | RN-009 |
| Valor 60,00 e 60,01 de alimentação | dia sem outras despesas | 60,00 integral; 60,01 aprova 60,00 e recusa 0,01 | RN-001 |
| Dia com 20,00 e dia seguinte 100,00 | alimentação | Dia seguinte paga 60,00; sem acúmulo | RN-001 |
| Estorno e despesa no mesmo dia | −45,00 e 50,00 de transporte | A despesa de 50,00 recebe 50,00 | RN-010 |
| `inicio` posterior a `fim` | | Entrada rejeitada com erro legível; sem resultado | RN-012 |
| `competencia` 2026-07 com `fim` 2026-08-05 | | Aviso `COMPETENCIA_INCONSISTENTE`; segue com `inicio`/`fim` | RN-007 |
| `competencia` 2026-07 com período 10/07 a 20/07 | | Sem aviso | RN-007 |
| Despesa sem `valor` legível | `valor` ausente, `null` ou `"72.50"` (texto) | `recusada`, `DADOS_INVALIDOS`; `valor_original` nulo; aprovado e recusado 0,00; não entra nos totais monetários | RN-012 |
| `em_viagem` ausente, `null` ou texto | d-014 com cada variação | Ausente: vale falso e recebe 60,00. `null` ou `"true"`: `DADOS_INVALIDOS` | RN-006, RN-012 |
| `descricao` ou `fornecedor` ausente, `null` ou número | d-006 com cada variação | Ausente: texto vazio e calculada normalmente. `null` ou número: `DADOS_INVALIDOS` | RN-012 |
| `quantidade_diarias` escrito como `2` e como `2.0` | d-010 | `2`: recebe 480,00. `2.0`: `DADOS_INVALIDOS` | RN-003, RN-012 |
| `quantidade_diarias` `2.0` ou `null` em alimentação | d-014 | Ignorado; recebe 60,00 | RN-003 |
| Chave repetida no mesmo objeto | dois `valor` na mesma despesa, com o mesmo valor | Entrada rejeitada; sem resultado | RN-012 |
| `competencia` inválida | ausente, `2026-13`, `2026-7` ou número | Entrada rejeitada; sem resultado | RN-012 |
| `inicio` igual a `fim` | período de 15/07 a 15/07 | Entrada válida; só despesas de 15/07 são aceitas | RN-007, RN-012 |
| Estorno com empate de arredondamento | valor −0,005 | Vira −0,01; `recusada`, `VALOR_NEGATIVO`; `total_estornos_ignorados` = −0,01 | RN-011, RN-010 |
| Valor que arredonda para zero | valor 0,004 ou −0,004 | Vira 0,00; `recusada`, `DADOS_INVALIDOS` | RN-011, RN-012 |
| Lista `despesas` vazia | `despesas: []` | `resultados` vazia; contagens 0; totais 0,00 | RN-012, RN-013 |
| Estrutura de `colaborador` e `periodo` inválida | `colaborador` ou `periodo` ausente, `null`, texto ou lista | Entrada rejeitada; sem resultado | RN-012 |
| `colaborador.id` inválido | ausente, `null` ou número (`417`) | Entrada rejeitada; sem resultado | RN-012 |
| `valor` de expoente extremo | `1E999999999`, `-1E999999999`, `1E-999999999` ou `1E-2147483648` | `recusada`, `DADOS_INVALIDOS`; `valor_original` nulo; aprovado e recusado 0,00; fora dos totais e de `total_estornos_ignorados`; arquivo aceito | RN-012 |
| `valor` exatamente nos limites | inteiro de 1.000 dígitos; `1E999`; `0.001E1000`; `1E-1000` | Aceitos como números comuns. `1E-1000` arredonda para 0,00: `recusada`, `DADOS_INVALIDOS`, `valor_original` 0,00 | RN-012, RN-011 |
| `valor` imediatamente além dos limites | inteiro de 1.001 dígitos; `1E1000`; `1E1001`; `1E-1001`; coeficiente de 1.001 dígitos | `recusada`, `DADOS_INVALIDOS`; `valor_original` nulo | RN-012 |
| Despesa de tamanho extremo e despesa válida no mesmo arquivo | `valor` `1E999999999` seguido de d-006 | A primeira `DADOS_INVALIDOS`; d-006 calculada normalmente (54,90); `total_aprovado` 54,90; `recusadas` 1 | RN-012 |
| `quantidade_diarias` de tamanho extremo | `1E1001` em hospedagem e em alimentação | Hospedagem: `DADOS_INVALIDOS`. Alimentação: ignorado | RN-003, RN-012 |
| Número bem formado grande contra número mal formado | `valor` `1E999999999` contra `valor` `1E` (ou `01`, `1.`) | Primeiro: só a despesa é recusada. Segundo: entrada rejeitada; sem resultado | RN-012 |

### 7.3 Política v4 e moedas (versão 2.0)

Resultados escritos à mão a partir das regras RN-014 a RN-016 e dos arquivos de
`exemplos/envelope/`. Cada despesa abaixo vem com `valor_original`, `valor_aprovado` e `valor_recusado`
em reais, na ordem `original / aprovado / recusado`; "–" é lista de motivos vazia; "nulo" é `null`.

**7.3.1 Exemplo oficial (`exemplos/despesas-exemplo.json`, `CC-ENG-PLATAFORMA`) com `--politica exemplos/envelope/politica-v4.json`, sem câmbio** (AMB-037):

| Caso | Original / aprovado / recusado | Status | `limite_aplicado` | Motivo | Diferença para a 7.1 |
|---|---|---|---|---|---|
| d-001 | 72,50 / 72,50 / 0,00 | `aprovada_integral` | 75,00 | – | limite 75,00 (era 60,00) |
| d-002 | 38,00 / 2,50 / 35,50 | `aprovada_parcial` | 75,00 | `LIMITE_EXCEDIDO` | saldo restante 2,50 |
| d-003 | 100,00 / 80,00 / 20,00 | `aprovada_parcial` | 80,00 | `LIMITE_EXCEDIDO` | igual |
| d-004 | 100,01 / 0,00 / 100,01 | `recusada` | nulo | `NOTA_FISCAL_AUSENTE` | igual |
| d-005 | 89,00 / 0,00 / 89,00 | `recusada` | nulo | `CATEGORIA_NAO_REEMBOLSAVEL` | igual |
| d-006 | 54,90 / 54,90 / 0,00 | `aprovada_integral` | 75,00 | – | limite 75,00 |
| d-007 | 54,90 / 0,00 / 54,90 | `recusada` | nulo | `DUPLICATA` | igual |
| d-008 | 41,00 / 0,00 / 41,00 | `recusada` | nulo | `FORA_DA_COMPETENCIA` | igual |
| d-009 | −45,00 / 0,00 / 0,00 | `recusada` | nulo | `VALOR_NEGATIVO` | igual |
| d-010 | 480,00 / 0,00 / 480,00 | `recusada` | nulo | `CATEGORIA_NAO_REEMBOLSAVEL` | hospedagem a 0,00 (era parcial, 250,00) |
| d-011 | 33,33 / 33,33 / 0,00 | `aprovada_integral` | 75,00 | – | limite 75,00 |
| d-012 | 47,20 / 47,20 / 0,00 | `aprovada_integral` | 75,00 | – | limite 75,00 |
| d-013 | 690,00 / 0,00 / 690,00 | `recusada` | nulo | `CATEGORIA_NAO_REEMBOLSAVEL` | a categoria vem antes da nota (era `NOTA_FISCAL_AUSENTE`) |
| d-014 | 61,00 / 61,00 / 0,00 | `aprovada_integral` | 75,00 | – | era parcial (60,00) |

Totais: 14 despesas; 5 integrais, 2 parciais, 7 recusadas; `total_aprovado` 351,43;
`total_recusado` 1510,41; `total_estornos_ignorados` −45,00; sem avisos (o centro está cadastrado e o período está no mês). Confere: 351,43 + 1510,41 = 1861,84, a soma dos valores positivos.

**7.3.2 `exemplos/envelope/despesas-envelope.json` (`CC-COMERCIAL`) com política e câmbio do envelope:**

| Caso | Entrada | Original / aprovado / recusado | Status | `limite_aplicado` | Motivo | Câmbio na saída |
|---|---|---|---|---|---|---|
| e-001 | representacao, 13/07, 340,00 BRL, com nota | 340,00 / 300,00 / 40,00 | `aprovada_parcial` | 300,00 | `LIMITE_EXCEDIDO` | nenhum (BRL explícito) |
| e-002 | alimentacao, 14/07, 22,00 EUR, com nota | 130,46 / 90,00 / 40,46 | `aprovada_parcial` | 90,00 | `LIMITE_EXCEDIDO` | EUR, 22.00, 5.93, 2026-07-14 |
| e-003 | alimentacao, 15/07, 14,50 EUR, sem nota | 85,26 / 85,26 / 0,00 | `aprovada_integral` | 90,00 | – | EUR, 14.50, 5.88, 2026-07-15 |
| e-004 | alimentacao, 18/07 (sábado), 30,00 EUR, com nota | 178,80 / 90,00 / 88,80 | `aprovada_parcial` | 90,00 | `LIMITE_EXCEDIDO` | EUR, 30.00, 5.96, 2026-07-17 |
| e-005 | transporte_urbano, 20/07, 40,00 USD, sem nota | 220,00 / 0,00 / 220,00 | `recusada` | nulo | `NOTA_FISCAL_AUSENTE` | USD, 40.00, 5.50, 2026-07-20 |
| e-006 | representacao, 21/07, 55,00 GBP, com nota | nulo / 0,00 / 0,00 | `recusada` | nulo | `COTACAO_INDISPONIVEL` | GBP, 55.00, nulo, nulo |
| e-007 | hospedagem, 22/07, 1200,00 BRL (3 noites só na descrição), com nota | 1200,00 / 400,00 / 800,00 | `aprovada_parcial` | 400,00 | `LIMITE_EXCEDIDO` | nenhum |
| e-008 | alimentacao, 23/07, 95,00 BRL, com nota | 95,00 / 90,00 / 5,00 | `aprovada_parcial` | 90,00 | `LIMITE_EXCEDIDO` | nenhum |
| e-009 | coworking, 24/07, 120,00 BRL, com nota | 120,00 / 0,00 / 120,00 | `recusada` | nulo | `CATEGORIA_NAO_REEMBOLSAVEL` | nenhum |
| e-010 | alimentacao, 27/07, 88,00 (sem `moeda`), com nota | 88,00 / 88,00 / 0,00 | `aprovada_integral` | 90,00 | – | nenhum |

Totais: 10 despesas; 2 integrais, 5 parciais, 3 recusadas; `total_aprovado` 1143,26;
`total_recusado` 1314,26; `total_estornos_ignorados` 0,00; sem avisos. Confere: 1143,26 + 1314,26 = 2457,52, a soma dos valores em reais das nove despesas com valor lido.

**7.3.3 `exemplos/envelope/despesas-envelope-cc-desconhecido.json` (`CC-SUPORTE-N2`, não cadastrado) com política e câmbio do envelope:**

| Caso | Entrada | Original / aprovado / recusado | Status | `limite_aplicado` | Motivo | Câmbio na saída |
|---|---|---|---|---|---|---|
| f-001 | alimentacao, 16/07, 58,00, com nota | 58,00 / 58,00 / 0,00 | `aprovada_integral` | 60,00 | – | nenhum |
| f-002 | hospedagem, 17/07, 310,00, com nota | 310,00 / 250,00 / 60,00 | `aprovada_parcial` | 250,00 | `LIMITE_EXCEDIDO` | nenhum |
| f-003 | representacao, 17/07, 190,00 BRL, com nota | 190,00 / 0,00 / 190,00 | `recusada` | nulo | `CATEGORIA_NAO_REEMBOLSAVEL` | nenhum |
| f-004 | transporte_urbano, 21/07, 12,00 USD, com nota | 65,76 / 65,76 / 0,00 | `aprovada_integral` | 80,00 | – | USD, 12.00, 5.48, 2026-07-21 |

Totais: 4 despesas; 2 integrais, 1 parcial, 1 recusada; `total_aprovado` 373,76;
`total_recusado` 250,00; `total_estornos_ignorados` 0,00; **um aviso** `CENTRO_CUSTO_SEM_POLITICA`.

**7.3.4 Variações da política v4 e da conversão:**

| Caso | Entrada | Comportamento esperado | Regra |
|---|---|---|---|
| Dois centros, mesma despesa | alimentação de 95,00 com nota, em `CC-COMERCIAL` e em `CC-ADM` | `CC-COMERCIAL`: 90,00 e 5,00; `CC-ADM`: 45,00 e 50,00 | RN-014 |
| `CC-ADM` e hospedagem | 310,00 com nota | 250,00 e 60,00 (cai no padrão) | RN-014, AMB-025 |
| `CC-ENG-PLATAFORMA` e hospedagem | 100,00 com nota; 690,00 sem nota | Ambas `CATEGORIA_NAO_REEMBOLSAVEL`, `limite_aplicado` nulo | RN-009, AMB-026 |
| Centro ausente, `null`, `""`, `7`, `cc-comercial` | alimentação de 90,00 | Política padrão (60,00 e 30,00) e um aviso | RN-014, AMB-024 |
| Sem arquivo de política | exemplo oficial | Resultados da 7.1, sem aviso | RN-014 |
| `representacao` em `CC-COMERCIAL`, em viagem | 450,00 com nota, `em_viagem` verdadeiro | Integral (limite 450,00) | RN-016, RN-006 |
| Duas `representacao` de 200,00 no dia | fornecedores diferentes | 200,00 e 100,00 | RN-016 |
| `moeda` ausente, `BRL`, `brl` | alimentação de 60,00 | Igual; nenhum campo de câmbio | RN-015 |
| `moeda` `eur` | 10,00 em 14/07 | Vale `EUR`: 59,30 | RN-015, AMB-029 |
| `moeda` `EURO`, `""`, `null`, `5` | alimentação | `DADOS_INVALIDOS` | RN-012 |
| Moeda estrangeira em sábado | 30,00 `EUR` em 18/07 | Usa 17/07 (5,96) | RN-015, AMB-030 |
| Antes da primeira cotação | 10,00 `USD` em 10/07 | `COTACAO_INDISPONIVEL` | RN-015 |
| Depois da última cotação | 10,00 `USD` em 31/07 | Usa 28/07 (5,51): 55,10 | RN-015, AMB-030 |
| Moeda que falta numa data | arquivo com 13/07 (`USD` e `EUR`) e 14/07 (só `USD`); 10,00 `EUR` em 14/07 | Usa a cotação `EUR` de 13/07 (a mais recente da própria moeda) | RN-015, AMB-030 |
| Arredondamento dos dois passos | 10,005 `EUR` × 5,00 e 10,01 `EUR` × 5,75 | 50,05 e 57,56 | RN-011, AMB-033 |
| Converte para zero | 0,01 `USD` com taxa 0,10 | `DADOS_INVALIDOS`; `valor_original` nulo, aprovado e recusado 0,00; `moeda` `USD`, `valor_na_moeda` 0,01, `taxa_cambio` e `data_cotacao` nulos | RN-012, RN-015, AMB-035 |
| Valor zero em moeda estrangeira | 0,00 `EUR`, ou 0,004 `EUR` | `DADOS_INVALIDOS` antes da conversão; `valor_original` nulo; `moeda` `EUR`, `valor_na_moeda` 0,00, `taxa_cambio` e `data_cotacao` nulos | RN-012, RN-015, AMB-035 |
| Estorno em moeda estrangeira | −10,00 `EUR` com taxa 5,00 | `VALOR_NEGATIVO`; `total_estornos_ignorados` −50,00 | RN-010, RN-015 |
| Duplicata em moeda | duas despesas idênticas em `EUR`; a mesma em `EUR` e em `USD` | Segunda `DUPLICATA`; a mistura não é duplicata | RN-008 |
| Limite em reais | 40,00 `USD` em 20/07 (220,00 em reais), com nota, em alimentação com limite 90,00 | Recebe 90,00 e recusa 130,00 | RN-015 |
| Nota em reais | 22,00 `EUR` (130,46) sem nota | `NOTA_FISCAL_AUSENTE`; com 14,50 `EUR` (85,26), segue | RN-005, AMB-034 |
| Ordem após a conversão | despesa em `GBP` sem cotação e fora do período | `COTACAO_INDISPONIVEL` (a conversão é do passo 1, antes da competência) | seção 8 |
| Arquivo de política inválido | `moeda_base` `USD`, `limite` −1 ou `60.005`, `periodicidade` `semana`, `hospedagem` com `dia`, chave repetida | Sem resultado, erro explicado | seção 4.3 |
| Arquivo de câmbio inválido | taxa 0, taxa −1, data `2026-02-30`, moeda `usd`, chave repetida | Sem resultado, erro explicado | seção 4.3 |

## 8. Ordem de aplicação das regras

A ordem muda o resultado: por exemplo, se o limite fosse aplicado antes da nota fiscal,
`d-004` (100,01, sem nota) receberia 80,00; com a nota antes, é recusada. Para cada
despesa, as regras se aplicam nesta ordem e **a primeira que impede o reembolso define
o motivo**; as seguintes não são avaliadas para aquela despesa (AMB-019).

1. **Validação de campos e valores, conversão e estorno (RN-012, RN-015, RN-010, RN-011).** Primeiro, campos e tipos válidos (obrigatório ausente ou `null`, e opcional presente com tipo incorreto ou `null`, inclusive `moeda`, invalidam a despesa) e `id` ainda não usado; depois, o `valor`: um número de tamanho extremo invalida a despesa antes de qualquer arredondamento; então valor arredondado a duas casas na moeda da despesa (valor zero é inválido); então, em moeda estrangeira, a conversão para reais pela cotação da data da despesa (sem cotação: `COTACAO_INDISPONIVEL`; resultado zero: inválido); por fim, valor negativo em reais é recusado como estorno. Daí em diante o valor é sempre em reais.
2. **Competência e categoria (RN-007, RN-009).** Primeiro a competência, depois a categoria; a categoria é normalizada por caixa e confrontada com a política aplicada (RN-014): categoria que a política não declara, ou declara com limite `0.00`, é `CATEGORIA_NAO_REEMBOLSAVEL`.
3. **Nota fiscal (RN-005).** Sobre o valor original em reais, arredondado, e o limiar da política aplicada.
4. **Duplicatas (RN-008).** Entre as despesas que passaram nos passos 1 a 3, a primeira ocorrência na ordem do arquivo segue; as seguintes são recusadas (a comparação usa a moeda e o valor na moeda da despesa). Assim, uma despesa recusada por falta de nota não impede que outra ocorrência comprovada seja avaliada.
5. **Condição de viagem e limite (RN-006, RN-003).** Verifica-se a consistência da condição de viagem entre as despesas de mesma categoria e data que chegaram a este passo (independentemente da posição no arquivo); depois determina-se o limite normal ou ampliado, na política aplicada, e, nas categorias por diária, multiplica-se por `quantidade_diarias`.
6. **Saldo e limite (RN-001, RN-002, RN-003, RN-004, RN-016).** As categorias de saldo diário (alimentação, transporte, representação) consomem o saldo na ordem do arquivo; hospedagem é limitada despesa a despesa.
7. **Registro (RN-013).** Resultado, status, motivo e totais.

**Despesa recusada em qualquer passo não consome saldo.**

A validação do arquivo inteiro (chave repetida, `colaborador` como objeto e `colaborador.id`
como texto, período, lista de despesas; RN-012; e os arquivos de política e de câmbio, seção 4.3)
acontece antes do passo 1; se falhar, não há resultado. A escolha da política aplicada (RN-014)
também acontece antes do passo 1, uma única vez para o arquivo.

## 9. Critérios de aceite

O sistema está pronto quando:

- [ ] O exemplo oficial, sem alteração, é processado e produz exatamente os valores da seção 7.1, incluindo os totais (3 / 4 / 7; 585,43; 1276,41; −45,00) e nenhum aviso.
- [ ] Cada despesa da entrada aparece exatamente uma vez na saída, na ordem original, inclusive as inválidas e as de `id` repetido.
- [ ] Para toda despesa de valor positivo, `valor_aprovado + valor_recusado = valor_original`; `total_aprovado + total_recusado` é igual à soma dos valores positivos da entrada.
- [ ] Toda despesa `aprovada_parcial` ou `recusada` tem exatamente um motivo com código previsto na seção 4; as `aprovada_integral` têm lista vazia.
- [ ] Cada caso das tabelas 7.1 e 7.2 produz o comportamento descrito.
- [ ] Trocar a ordem de duas despesas de alimentação do mesmo dia muda quem recebe o saldo, e só isso.
- [ ] Uma despesa recusada por falta de nota não impede que uma ocorrência idêntica com nota seja avaliada (RN-008).
- [ ] Uma despesa com `id` repetido é recusada como `DADOS_INVALIDOS` e a primeira ocorrência é calculada normalmente (RN-012).
- [ ] Rodar duas vezes a mesma entrada produz saídas idênticas.
- [ ] Um arquivo no formato original, sem `em_viagem` nem `quantidade_diarias`, é aceito.
- [ ] Nenhum valor monetário da saída tem mais de duas casas decimais, e nenhum centavo difere do cálculo decimal exato.
- [ ] Nenhuma regra altera seu comportamento por causa do texto de `descricao` ou `fornecedor`, exceto a comparação de duplicatas.
- [ ] Despesas inválidas são recusadas sem impedir as demais; entrada ilegível, com chave repetida, com período inválido, com `colaborador` ou `periodo` que não seja objeto, com `colaborador.id` ausente, `null` ou que não seja texto, ou sem lista de despesas gera erro legível e nenhum resultado.
- [ ] Despesa cujo `valor` não pôde ser lido sai com `valor_original` nulo e 0,00 em aprovado e recusado, e não contribui com valor monetário para os totais (RN-012).
- [ ] Um número bem formado de tamanho extremo no `valor` (mais de 1.000 dígitos de coeficiente, expoente fora de −1.000 a +1.000, ou mais de 1.000 dígitos inteiros) recusa só a despesa, com `DADOS_INVALIDOS` e `valor_original` nulo, sem derrubar o arquivo nem as demais despesas; um número mal formado rejeita o arquivo (RN-012, AMB-022).
- [ ] Campo opcional ausente usa o padrão; presente com tipo incorreto ou `null` invalida a despesa (RN-012).
- [ ] `quantidade_diarias` só vale escrito como número inteiro: `2` vale e `2.0` invalida a despesa em hospedagem; em outras categorias o campo é ignorado, inclusive `null` e `2.0` (RN-003, RN-012).
- [ ] Chave repetida em qualquer objeto rejeita o arquivo inteiro, sem resultado (RN-012).
- [ ] `competencia` ausente, de outro tipo ou com mês inexistente rejeita a entrada; `competencia` válida mas divergente de `inicio`/`fim` gera apenas o aviso (RN-007, RN-012).
- [ ] O empate de arredondamento em valor negativo se afasta do zero: −0,005 vira −0,01 (RN-011).
- [ ] A lista `despesas` vazia produz `resultados` vazia, contagens 0 e totais monetários 0,00 (RN-012).
- [ ] Cada regra RN-001 a RN-016 tem pelo menos um teste automatizado que cita seu ID.
- [ ] Sem arquivo de política e sem arquivo de câmbio, o sistema produz exatamente os resultados da versão 1.4, inclusive o exemplo oficial (seção 7.1), e a saída das despesas em reais não ganha nenhum campo (AMB-035, AMB-036, AMB-037).
- [ ] Com `exemplos/envelope/politica-v4.json` e `exemplos/envelope/cambio.json`, os dois arquivos de despesas do envelope e o exemplo oficial produzem os resultados das seções 7.3.1 a 7.3.3, incluindo o aviso e os campos de câmbio.
- [ ] Nenhum limite da política v4 está escrito no programa: mudar um valor do arquivo de política muda o resultado (RN-014).
- [ ] Centro de custo não cadastrado, ausente ou inválido usa a política padrão e avisa; categoria não declarada pelo centro cai no padrão; limite 0,00 recusa por `CATEGORIA_NAO_REEMBOLSAVEL` (RN-014, RN-009, AMB-023 a AMB-026).
- [ ] A categoria `representacao` funciona como saldo diário onde a política a declara e é recusada onde não declara (RN-016).
- [ ] Despesa em moeda estrangeira é convertida pela cotação da data (ou da anterior mais recente), com dois arredondamentos; limites, nota fiscal, saldo e totais usam reais; moeda sem cotação é `COTACAO_INDISPONIVEL` (RN-015).
- [ ] Arquivo de política ou de câmbio inválido, ou inexistente, não produz resultado (seção 4.3).

### Limitações conhecidas

- **A regra de viagem nunca é acionada no exemplo oficial,** porque o formato original não tem o campo `em_viagem`. O sistema tende a pagar menos do que o devido a quem de fato viajou (por exemplo, `d-003`, `d-004`, `d-010` e `d-011`), e a correção depende de a entrada trazer o campo.
- **`d-010` recebe 250,00 no exemplo oficial,** embora a descrição fale em duas diárias, porque `quantidade_diarias` não existe no formato original.
- **A regra de duplicatas pode recusar duas despesas legítimas idênticas** (RN-008), inclusive quando só `tem_nota_fiscal` as diferencia e ambas passam na nota.
- **Duas despesas distintas que reaproveitem o mesmo `id`:** a segunda é recusada como inválida, mesmo sendo legítima; é preciso corrigir o `id` na entrada (RN-012).
- **Estornos não compensam nada;** o colaborador não vê abatimento de uma corrida cancelada.
- **O resultado depende da ordem do arquivo** quando várias despesas disputam o mesmo saldo diário.
- **Variações de escrita além da caixa** (acentos, espaços) tornam a categoria desconhecida e a despesa é recusada.
- **Uma despesa recusada por saldo esgotado** recebe 0,00 mesmo que, isoladamente, estivesse dentro do limite.
- **Só o primeiro impedimento é informado:** uma despesa recusada por mais de um motivo mostra apenas o primeiro na ordem da seção 8.
- **Arquivos com mais de um colaborador ou período** não são suportados e seu comportamento não é especificado.
- **Chave repetida invalida o arquivo inteiro,** mesmo quando os valores repetidos são iguais; a correção é na entrada (RN-012).
- **Inteiro escrito com parte decimal** (`2.0`) é recusado em `quantidade_diarias` de despesa de hospedagem, mesmo representando um inteiro; em outras categorias o campo é ignorado (RN-003).
- **`colaborador.id` numérico** (por exemplo, `417`) é rejeitado, mesmo sendo um identificador plausível; o contrato exige texto (RN-012).
- **Despesa de valor ilegível** sai com 0,00 em aprovado e recusado; só o `valor_original` nulo a distingue de uma despesa sem nada a recusar (RN-012).
- **Os limites de 1.000 dígitos e de expoente ±1.000 são de segurança, não de negócio** (AMB-022): um número legítimo, mas maior que isso, seria recusado como inválido. Nenhuma despesa real se aproxima deles. Os limites são fixos; não há arquivo de configuração para eles.
- **A taxa de uma data sem cotação é a mais recente anterior, de qualquer idade** (AMB-030): um arquivo de câmbio com lacuna longa converte com taxa velha. A `data_cotacao` da saída mostra qual foi usada.
- **O centro de custo não cadastrado, ou digitado diferente (`cc-comercial`), cai no padrão** com um aviso (AMB-023, AMB-024); o sistema não aproxima nomes.
- **Categoria omitida pela tabela de um centro cai no padrão** (AMB-025): para negar uma categoria é preciso escrever `limite 0.00`. A decisão deve ser confirmada com o financeiro.
- **`vigencia` não tem efeito** (AMB-038).
- **A fila de aprovação manual acima de R$ 500 (item C) não existe** (seção 3).
- **Despesa em moeda estrangeira sem cotação** tem `valor_original` nulo e 0,00 em aprovado e recusado: só a moeda e o `valor_na_moeda` a distinguem de uma sem nada a recusar (AMB-031, AMB-035).

## 10. O que fica em aberto

Nenhuma ambiguidade está sem decisão: todas têm decisão e justificativa na seção 6
(AMB-001 a AMB-039). Uma delas, a AMB-025, está decidida mas marcada "a confirmar com o
financeiro". O que resta são as limitações conhecidas
da seção 9 e os itens declarados fora de escopo na seção 3. Três decisões da política v4
(AMB-025, AMB-031 e AMB-036) foram tomadas pelo agente de implementação, com a justificativa
registrada, por autorização do autor para decidir o que fosse justificável (D-005, D-006); o
autor pode revertê-las.
