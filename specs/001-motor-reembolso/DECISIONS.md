# Log de Decisões e Mudanças de Spec

> Uma entrada **toda vez** que a spec mudar. Este arquivo é a prova de que a spec
> foi tratada como artefato vivo e não como cerimônia de abertura.
>
> Spec que não muda em dois dias é spec que ninguém consultou. Mudança não é
> demérito — mudança não registrada é.

Ordem cronológica inversa: a mais recente primeiro.

---

## D-006 — Despesas em moeda estrangeira: conversão pela taxa da data (RN-015, AMB-029 a AMB-035) · `2026-12-06`

**Data da decisão:** 2026-12-06.

**Gatilho:** requisito B do envelope lacrado (`exemplos/envelope/00-ENVELOPE-LACRADO.md`): "a entrada
agora pode trazer um campo `moeda` (ISO 4217); quando ausente, assume-se `BRL`"; "a conversão usa a
taxa da data da despesa, não a taxa de hoje"; "os limites da política são sempre em BRL". O
`cambio.json` do envelope só traz cotações de dias úteis, só `USD` e `EUR`, e a entrada traz uma
despesa em `GBP` (sem cotação) e uma em sábado.

**Decisões** (cada uma com alternativas e justificativa na seção 6 da spec 2.0):

| AMB | Decisão |
|---|---|
| AMB-029 | `moeda` ausente = `BRL`; presente deve ser texto de três letras (sem distinção de caixa); outra coisa, inclusive `null`, é `DADOS_INVALIDOS`. Sem lista ISO fixa. |
| AMB-030 | Cotação da data da despesa; sem ela, a mais recente anterior, de qualquer idade; nenhuma anterior: recusa. A data usada sai em `data_cotacao`. |
| AMB-031 | **Código novo `COTACAO_INDISPONIVEL`** para moeda sem cotação utilizável; `valor_original` nulo, aprovado e recusado 0,00. Alternativa descartada: reaproveitar `DADOS_INVALIDOS` (como na D-001). |
| AMB-032 | A taxa é "reais por uma unidade"; `moeda_base` deve ser `BRL`. |
| AMB-033 | Dois arredondamentos (valor na moeda e produto pela taxa), metade para cima. |
| AMB-034 | A conversão ocorre no passo 1 (depois do valor zero, antes do estorno); nota fiscal, estorno, limites, saldos e totais em reais; duplicata compara moeda e valor na moeda. |
| AMB-035 | Valores monetários da saída em reais; campos `moeda`, `valor_na_moeda`, `taxa_cambio` e `data_cotacao` só em despesa de moeda estrangeira, para a saída em reais não mudar. |
| Item C | **Fora de escopo** (spec, seção 3): a fila de aprovação manual acima de R$ 500 não é implementada. |

**Decisões tomadas pelo agente de implementação.** O autor autorizou decidir, de forma justificada, o
que não mudasse materialmente o contrato (mensagem de 2026-12-06). Foram tomadas pelo agente:
AMB-030 (que a taxa anterior de qualquer idade vale), AMB-031 (código novo) e AMB-033 (dois
arredondamentos). O autor pode reverter qualquer uma delas; reverter AMB-031 muda só o código de
motivo (um enum e um texto).

**O que mudou na spec** (1.4 → 2.0): seção 3 (nada de câmbio automático; item C fora), 4.1 (`moeda`,
`valor`), 4.2 (campos de câmbio, `COTACAO_INDISPONIVEL`, totais em reais), 4.3 (formato do arquivo de
câmbio), RN-005, RN-008, RN-010, RN-011, RN-012, **RN-015 (nova)**, seção 7.3, seção 8 (passo 1),
seção 9.

**O que isso invalidou:** a linha "Não converte moedas; todos os valores são reais" (seção 3, v1.4).
Nenhum resultado do Desafio 1: sem `moeda` tudo é `BRL`, e a saída em reais não ganha campos.

**Tasks afetadas:** T-035 (câmbio), T-036 (moeda e conversão), T-037 (saída), T-038 (CLI), T-039
(aceite). Nenhuma task do Desafio 1 foi reaberta.

**Casos de teste:** cotações do `cambio.json` (14/07, 15/07, 20/07, 21/07), sábado 18/07 (usa 17/07),
GBP, antes da primeira e depois da última cotação, moeda que falta numa data, arredondamento dos dois
passos, converte-para-zero, estorno em moeda, duplicata em moeda, `moeda` inválida, nota e limite em
reais, ordem do passo 1, arquivo de câmbio inválido.

**Custo:** uma classe nova no núcleo (`TabelaDeCambio`), uma de leitura, um passo novo na passagem A,
campos novos em `Despesa`, `ResultadoDespesa` e no escritor; a ordem da passagem A continua em um só
lugar (DT-001) e ganhou uma linha.

---

## D-005 — Política externa por centro de custo (RN-014, RN-016, AMB-023 a AMB-028, AMB-036 a AMB-038) · `2026-12-06`

**Data da decisão:** 2026-12-06.

**Gatilho:** requisito A do envelope lacrado: "os limites passam a variar por centro de custo ... o
motor precisa ler a política de fora" (`exemplos/envelope/politica-v4.json`); `CC-COMERCIAL` ganha
`representacao` (300 por dia); `CC-ENG-PLATAFORMA` não reembolsa hospedagem; "centros sem entrada
usam a política padrão". O próprio `exemplos/despesas-exemplo.json` declara `CC-ENG-PLATAFORMA`.

**Decisões** (cada uma com alternativas e justificativa na seção 6 da spec 2.0):

| AMB | Decisão |
|---|---|
| AMB-023 | Centro não cadastrado: bloco `padrao` inteiro e aviso `CENTRO_CUSTO_SEM_POLITICA`, só se o arquivo tem ao menos um centro cadastrado. |
| AMB-024 | Centro ausente, `null`, vazio ou de tipo errado = "não informado" (padrão e aviso); nunca invalida a entrada; comparação exata. |
| AMB-025 | **Categoria que o centro não declara cai no `padrao`**; só `limite 0.00` explícito nega. Alternativa descartada: a tabela do centro substitui o padrão. **A confirmar com o financeiro.** |
| AMB-026 | Limite `0.00` = categoria fora da política: `CATEGORIA_NAO_REEMBOLSAVEL`, passo 2, `limite_aplicado` nulo. |
| AMB-027 | `representacao` usa o mecanismo de saldo diário, com viagem e nota fiscal como qualquer categoria. |
| AMB-028 | `periodicidade`: `dia` (saldo diário) ou `diaria` (por despesa × `quantidade_diarias`); hospedagem deve ser `diaria`, as outras `dia`. |
| AMB-036 | `--politica` e `--cambio` opcionais; sem política vale a v3 embutida (preserva o contrato e os resultados da 1.4); arquivo inválido ou inexistente: código 1. |
| AMB-037 | A seção 7.1 vale sem arquivo de política; a seção 7.3.1 traz o exemplo oficial com a política v4. |
| AMB-038 | `vigencia` é informativa. |
| (T-033) | Ordem dos avisos na saída: `COMPETENCIA_INCONSISTENTE`, depois `CENTRO_CUSTO_SEM_POLITICA` (seção 4.2). Centro `""` ou só espaços nunca casa com centro cadastrado: vale "não informado" mesmo que o arquivo cadastre um centro de nome vazio. Decisões do agente, por parecer do `sdd-reviewer`. |
| (T-036) | `moeda` aceita só letras ASCII `A-Z` e `a-z` (três); letras acentuadas e outros símbolos são `DADOS_INVALIDOS`. Detalhe de AMB-029, decisão do agente; agora também escrito na spec (AMB-029 e seção 4.1). |
| (auditoria final) | Despesa de moeda estrangeira recusada por **valor zero** ou por **conversão que dá 0,00** sai com `valor_original` nulo, aprovado e recusado 0,00, `moeda` e `valor_na_moeda` preenchidos e `taxa_cambio` e `data_cotacao` nulos (a conversão não terminou). Lacuna da spec 2.0 descoberta na auditoria: o código já fazia assim e os testes já fixavam; a spec (4.2, AMB-035, 7.3.4) passou a dizer. Diferente do zero em `BRL`, que sai com 0,00 (RN-012). Decisão do agente; o autor pode preferir `valor_original` 0,00, o que mudaria o código e dois testes. |
| AMB-039 | (acrescentada na T-032, por parecer do `sdd-reviewer`) "inteiro" e "no máximo duas casas" valem pelo texto escrito, como na RN-003: percentual `50.0` e limite `60.000` são inválidos. Decisão do agente; o autor pode reverter. |

**Decisões tomadas pelo agente de implementação:** AMB-025, AMB-026 e AMB-036 (por autorização do
autor, com justificativa). O autor pode reverter; a AMB-025 é a de maior efeito financeiro.

**O que mudou na spec** (1.4 → 2.0): cabeçalho e resumo das mudanças, seção 1, 4.1 (`centro_custo`),
4.2 (`limite_aplicado`, aviso novo), **4.3 (nova: arquivos de política e de câmbio)**, RN-001 a RN-003
e RN-005/RN-006 (números são os da política padrão), RN-009 (categorias da política aplicada), RN-012,
RN-013, **RN-014 e RN-016 (novas)**, AMB-023 a AMB-039, seções 7, 8, 9 e 10.

**O que isso invalidou:**

- **D-002, confirmação 2** ("`colaborador.centro_custo` é informativo, não é lido nem validado"): com
  arquivo de política o centro escolhe a tabela. Sem arquivo continua sem efeito, qualquer que seja o tipo.
- **Plan DT-005** ("política em objeto no código, não em arquivo"): substituída pela DT-013 (plano 1.4);
  a v3 continua sendo um objeto embutido, e o arquivo é a segunda forma de criar a política.
- **Plan DT-007**: o código de saída 1 passa a incluir arquivo de política ou de câmbio inválido.
- **CLAUDE.md** ("fora de escopo: arquivo de configuração da política"): já ajustado (commit
  `e1330b3`); a linha "Política (60/80/250 ...) em um único objeto `Politica`" e as referências à spec 1.4
  são ajustadas junto com a atualização formal.
- **Testes do Desafio 1 que descrevem o contrato antigo** (alterados só nesta parte, sem mudar nenhum
  resultado esperado de regra): o teste de `Codigo` em `ModeloTest` ("exatamente os códigos da seção
  4.2", agora com `COTACAO_INDISPONIVEL` e `CENTRO_CUSTO_SEM_POLITICA`), a sanidade do gerador em
  `PropriedadesGeraisTest` (só ignora os dois códigos novos, que o gerador de despesas em BRL não
  produz; nenhuma propriedade foi relaxada), o teste de `LeitorDeEntradaTest` que dizia que
  `centro_custo` de qualquer tipo "não tem efeito" (D-002, confirmação 2; agora só `nome` não tem
  efeito e outro teste confere a entrega bruta de `centro_custo`) e as asserções do `CliTest` sobre a
  mensagem de uso. Também receberam acréscimos, sem tocar em nenhum caso existente: `ElegivelDeTeste`
  (sobrecargas novas com `Politica`) e `Rn009CategoriasTest` (testes novos no fim, da T-031). O exemplo oficial, a tabela 7.2 e todos os testes das RN-001 a RN-013
  continuam valendo sem alteração, porque a política v3 embutida é o comportamento sem argumentos.

**Tasks afetadas:** T-031 a T-034 (política, leitor, centro de custo, categorias), T-038 (CLI), T-039
(aceite), T-040 (documentação). Nenhuma task do Desafio 1 foi reaberta.

**Casos de teste:** os de RN-014 e RN-016 (centros do `politica-v4.json`, centro desconhecido,
ausente, `null`, vazio, tipo errado, `cc-comercial`, `CC-ADM` sem hospedagem, `CC-ENG-PLATAFORMA`
hospedagem), arquivo de política válido e inválido (campo a campo), exemplo oficial com a política v4
(seção 7.3.1), os dois arquivos de despesas do envelope (7.3.2 e 7.3.3), regressão do exemplo oficial
sem política (7.1).

**Custo:** o `Politica` virou um conjunto de regras por categoria (com compatibilidade para a v3); uma
classe de seleção por centro de custo; um leitor novo; `LimiteDaDespesa`, `PassagemC` e
`ValidacaoDeCategoria` deixaram de decidir por um enum fixo de três categorias.

---

## D-004 — Consistência de viagem também na hospedagem (RN-006, AMB-009) · `2026-12-05`

**Data da decisão:** 2026-12-05.

**Gatilho:** revisão da T-018 (passagem B) pelo `sdd-reviewer`. A spec 1.3 diz "todas as despesas
de mesma categoria e mesma data" sem exceção, mas a justificativa da AMB-009 só fala de saldo
compartilhado, e a hospedagem não tem saldo compartilhado (AMB-017). Ficava ambíguo se duas
hospedagens da mesma data precisam concordar sobre `em_viagem`. A implementação da T-018 já
agrupava todas as categorias, por leitura literal do texto.

**Alternativas avaliadas:**

| | Tratamento | Consequência |
|---|---|---|
| **A** | **A verificação vale para todas as categorias, inclusive hospedagem (escolhida)** | Leitura literal do texto da RN-006; mesmo critério para qualquer categoria; nenhuma exceção a explicar. |
| B | A verificação vale só onde há saldo compartilhado (alimentação e transporte) | Segue a justificativa da AMB-009, mas cria uma exceção que a regra não escreve, e duas hospedagens contraditórias no mesmo dia seriam pagas com tetos diferentes. |

**Decisão (autor, 2026-12-05): opção A.** Duas ou mais despesas de hospedagem da mesma data que
chegaram ao passo 5 da seção 8 devem ter a mesma condição de viagem. Se divergem, todas as
despesas desse grupo são recusadas com `VIAGEM_INCONSISTENTE`, 0,00 cada, sem consumir nada. Se
concordam, cada uma continua sendo avaliada sozinha contra o seu limite (250,00 por diária, ou
375,00 em viagem, vezes `quantidade_diarias`), sem saldo compartilhado. A regra de ampliação dos
limites em viagem (RN-006) e a regra de limite por despesa na hospedagem (RN-003, AMB-017) não
mudam.

**Justificativa:** não há como saber qual declaração está certa quando duas despesas do mesmo dia
e categoria se contradizem sobre a viagem, e pagar qualquer uma seria apostar (a mesma razão da
AMB-009); a ampliação do limite depende dessa condição tanto na hospedagem quanto no resto.

**O que mudou na spec** (1.3 → 1.4): RN-006 (uma frase na regra e um aceite novo), AMB-009
(decisão e justificativa citam a hospedagem), seção 7.2 (uma linha nova). Nenhuma regra nova:
é um esclarecimento do que o texto já dizia.

**O que isso invalidou:** nada. Nenhum valor nem total do exemplo oficial muda, porque o formato
original não tem `em_viagem` e a regra nunca é acionada nele.

**Impacto técnico:** nenhum no `plan.md` (a DT-001 já descreve o agrupamento por categoria e
data) e nenhum no código: a passagem B (T-018) e o teste `rn006_hospedagem_tambem` já seguem esta
decisão. Os documentos que citam a versão da spec foram atualizados para 1.4.

**Tasks afetadas:** nenhuma foi reaberta. T-018 (`[x]`) já cumpre a decisão; a rastreabilidade
passa a citá-la (matriz, linha D-004). Nenhuma task muda de estado ou de hash.

**Casos de teste:** o teste de hospedagem em conflito de viagem da T-018 recebe a tag
`@Tag("D-004")` e um caso de hospedagens concordantes (ambas verdadeiras e ambas ausentes) que
seguem avaliadas sozinhas.

**Custo:** documentação (spec, este registro, referências de versão) e a etiqueta de um teste.

---

## D-003 — Limite de tamanho para números da entrada (`valor`) · `2026-12-05`

**Data da decisão:** 2026-12-05.

**Gatilho:** execução da T-011 (valor ilegível e valor zero). Ao planejar o arredondamento do
`valor`, a análise do plano apontou "números enormes" como risco de exceção não tratada
(`plan.md`, seção 7). Um teste descartável em Java 21 confirmou o problema com números bem
formados: `1E999999999`, `-1E999999999` e `1E-999999999` fazem o arredondamento lançar
`ArithmeticException`; `1E-2147483648` faz a leitura lançar `NumberFormatException`; `1E10000000`
funciona, mas leva 5,5 s e gera 11 milhões de dígitos; `1E100000` e `1E1000000` funcionam.
A spec 1.2 e o plano 1.2 não definiam o comportamento (o plano dizia só "exceção inesperada: código
3" e "número grande demais para o Jackson: arquivo ilegível, código 1").

**Alternativas avaliadas:**

| | Tratamento | Consequência |
|---|---|---|
| A | Despesa inválida (`DADOS_INVALIDOS`, `valor_original` nulo) quando o arredondamento lança exceção | Coerente com "um item ruim não derruba os outros", mas não cobre a faixa lenta e pesada em memória. |
| B | Erro de arquivo, código 1 | Um item ruim derruba o arquivo inteiro; contradiz o espírito da AMB-018. |
| C | Deixar como exceção inesperada, código 3 | Nenhuma regra nova, mas o resultado é imprevisível e a faixa lenta continua. |
| **D** | **A, com limites explícitos de tamanho (escolhida)** | Cobre as duas faixas; exige fixar os limites, que são regra nova. |

**Decisão (autor, 2026-12-05): opção D.** Um número bem formado é "de tamanho extremo" se
passar de qualquer um destes limites, conferidos sobre o número como foi escrito e antes de
qualquer arredondamento:

1. mais de 1.000 dígitos no coeficiente (todos os dígitos escritos antes do expoente, contando
   os da parte decimal e os zeros, sem sinal nem ponto);
2. expoente escrito fora do intervalo de −1.000 a +1.000;
3. mais de 1.000 dígitos na parte inteira do valor, depois de aplicado o expoente (zeros à
   esquerda não contam; o valor zero nunca excede este limite).

Em `valor`, a despesa é recusada com `DADOS_INVALIDOS` e `valor_original` nulo (como o valor não
lido da AMB-020), sem derrubar as demais despesas. Número mal formado continua tornando o arquivo
ilegível. Não vira erro de arquivo nem código de saída 3.

**O que mudou na spec** (1.2 → 1.3): seção 4.1 (parágrafo "Tamanho dos números" e linha de
`valor`), seção 4.2 (`valor_original` nulo), RN-012 (regra, definição, 6 aceites), seção 8,
passo 1, **AMB-022 (nova)**, seção 7.2 (6 linhas novas), seção 9 (1 critério e 1 limitação),
seção 10 (AMB-001 a AMB-022).

**Esclarecimento adotado ao redigir (dentro da decisão, sem regra nova):** os mesmos limites se
aplicam a qualquer número da entrada, e o único outro número lido de uma despesa é
`quantidade_diarias` (só em hospedagem). Nela, um número de tamanho extremo invalida a despesa,
em vez de ser tratado como arquivo ilegível; em outras categorias o campo continua ignorado. O
autor pode reverter este item se quiser restringir os limites ao `valor`.

**O que isso invalidou:**

- Nenhuma decisão aprovada, nenhum valor e nenhum total do exemplo oficial.
- O comportamento técnico da T-006 ("número com mais de 1.000 caracteres é erro de arquivo",
  limite padrão do Jackson; `plan.md`, DT-011-A e DT-003): agora um número bem formado desse
  tamanho é classificado individualmente. A linha da DT-011-A foi substituída e a DT-003
  ganhou o tratamento descrito abaixo.
- A afirmação do plano de que `quantidade_diarias` não tem teto: passa a valer o limite de 1.000
  dígitos (na prática já havia um teto de 1.000 caracteres, por causa do limite do Jackson).

**Impacto técnico no `plan.md`** (1.2 → 1.3): o Jackson em modo árvore (`readTree`) não permite
classificar cada número individualmente: o limite padrão de 1.000 caracteres do analisador
transforma um número longo em erro de arquivo, e `1E-2147483648` aborta a leitura inteira com
`NumberFormatException`. O leitor passa a ler pelos tokens do analisador (`JsonParser`), que
entrega o texto de cada número sem criar `BigDecimal`, e a classificar o tamanho pelo texto antes
de qualquer conversão (DT-003, DT-012). A arquitetura (leitor, valores brutos, núcleo) e o
Jackson como biblioteca não mudam.

**Tasks afetadas:** T-006 (ajuste corretivo do leitor, com rastreabilidade em T-011; T-006
continua `[x]` com o mesmo hash), T-011 (limites e tamanho extremo), T-012 (estorno: valor de
tamanho extremo, mesmo negativo, não é estorno). T-009 e T-010 não mudam. Nenhuma task concluída
foi reaberta.

**Casos de teste novos:** `1E999999999`, `-1E999999999`, `1E-999999999`, `1E-2147483648`;
exatamente nos limites e imediatamente além (coeficiente, expoente e dígitos inteiros);
número mal formado contra número bem formado grande; arquivo com uma despesa de tamanho extremo
e outra válida; `quantidade_diarias` de tamanho extremo.

**Custo:** 4 arquivos de documentação (`spec.md`, `plan.md`, `tasks.md` e este registro) e um
ajuste interno do leitor (T-011); sem mudança em tasks concluídas além desse ajuste.

---

## D-002 — Sete comportamentos de borda da entrada e da saída (PD-1 a PD-7) · `2026-12-04`

**Data da decisão:** 2026-12-04.

**Gatilho:** revisão do `plan.md` antes da aprovação. Ao detalhar o leitor e a validação,
o Claude listou na DT-011 (grupo C) sete comportamentos observáveis que a `spec.md` 1.1
não determinava, cada um com alternativas e uma recomendação, e marcou todos como
pendentes de decisão. O autor decidiu os sete em 2026-12-04.

**Contexto — `spec.md` de 1.1 para 1.2.** A spec 1.1 estava aprovada, e o `plan.md` ainda
não. Nenhum código, `tasks.md` ou teste existe. Esta entrada completa lacunas da 1.1; não
reverte nenhuma decisão aprovada. As duas pendências listadas em D-001 ("Pendências
decorrentes") foram resolvidas em 2026-12-01, na versão 1.1; D-001 não foi alterado.

**O que mudou na spec** (de → para):

1. **PD-1 — valor ilegível (RN-012, seção 4.2, AMB-020).** De: "campos não lidos saem nulos",
   sem dizer o que sai em aprovado e recusado. Para: `valor_original` nulo; `valor_aprovado`
   e `valor_recusado` 0.00; despesa recusada com `DADOS_INVALIDOS`; não contribui com valor
   monetário para os totais (conta em `recusadas`).
2. **PD-2 — campos opcionais (seção 4.1, RN-012, AMB-021).** De: "ausente usa o padrão", sem
   tratar `null` nem tipo incorreto em `descricao` e `fornecedor`. Para: ausente usa o
   padrão; presente com tipo incorreto ou `null` invalida a despesa (`descricao`, `fornecedor`,
   `em_viagem` e, em hospedagem, `quantidade_diarias`).
3. **PD-3 — `quantidade_diarias` (RN-003, RN-012, AMB-004).** De: "inteiro positivo", sem
   definir se `2.0` conta. Para: só número escrito como inteiro, sem parte decimal nem
   expoente; `2.0` é inválido.
4. **PD-4 — chave repetida (RN-012, AMB-018).** De: não tratado. Para: objeto com chave
   repetida, em qualquer nível, invalida o arquivo inteiro (sem resultado, erro legível).
5. **PD-5 — `competencia` (seção 4.1, RN-007, RN-012, AMB-010).** De: "período válido" sem
   definição. Para: `competencia` é texto `AAAA-MM` com mês de calendário válido; ausente,
   de outro tipo ou com mês inexistente é erro de entrada; se válida mas divergente de
   `inicio`/`fim`, mantém-se o aviso da RN-007.
6. **PD-6 — arredondamento de negativos (RN-011, AMB-014).** De: "metade para cima" sem
   dizer o sentido nos negativos. Para: o arredondamento vale sobre o valor absoluto; o
   empate se afasta do zero (−0,005 vira −0,01).
7. **PD-7 — lista vazia (seção 4.2, RN-012, RN-013, AMB-018).** De: "sem lista `despesas`"
   ambíguo. Para: lista vazia é válida; `resultados` vazia, contagens 0 e totais monetários
   0.00.

**Por quê (justificativas de negócio):**

- *PD-1.* Nada pode ser aprovado sobre um valor desconhecido. Manter aprovado e recusado
  sempre numéricos faz os totais somarem sem tratar nulos, e `valor_original` nulo já
  distingue "valor não lido" de "nada a recusar".
- *PD-2.* Uma regra só e verificável: apenas a ausência da chave autoriza o padrão. Tratar um
  dado presente e errado como ausente pagaria a mais ou a menos sem aviso.
- *PD-3.* "Inteiro" no formato é verificável sem interpretação; recusar `2.0` nunca paga a
  mais do que foi declarado.
- *PD-4.* Chave repetida torna ambíguo qual valor vale; resolvê-la em silêncio esconderia o
  conflito, o que a spec evita em todas as outras regras.
- *PD-5.* `competencia` é obrigatória; um valor impossível de interpretar é erro de entrada,
  não um rótulo a ignorar.
- *PD-6.* Um único sentido de arredondamento para positivos e negativos, sem regra extra.
- *PD-7.* Um período sem despesas é entrada legítima e deve produzir resultado vazio coerente.

**O que isso invalidou:**

- Nenhuma decisão aprovada da spec 1.1, nenhum valor e nenhum total do exemplo oficial
  (14 resultados; 3 + 4 + 7; 585,43; 1276,41; −45,00; sem avisos): o exemplo não contém
  nenhum desses casos.
- A seção 4.2 da 1.1 dizia que "campos não lidos aparecem como nulos" sem exceção; agora
  `valor_aprovado` e `valor_recusado` são sempre numéricos.
- O `plan.md` (baseado na spec 1.1) ficou desatualizado: os itens PD-1 a PD-7 da DT-011 foram
  decididos, e a DT-003 e a DT-004 citam PD-4 e PD-6 como pendentes.

**Esclarecimentos adotados ao redigir a spec (confirmados pelo autor em 2026-12-04; ver "Conclusão" abaixo):**

1. **`quantidade_diarias` fora de hospedagem.** A decisão PD-2 diz que campo presente com
   tipo incorreto ou `null` invalida a despesa. Para não contradizer a AMB-004 e a RN-003,
   já aprovadas ("em despesa de outra categoria, o campo é ignorado"), a spec mantém o campo
   conferido **só em hospedagem**: `2.0` ou `null` em alimentação é ignorado.
2. **`colaborador.nome` e `colaborador.centro_custo`** não são validados, por serem
   informativos e não influenciarem nenhuma regra; a decisão PD-2 foi lida como válida para os
   campos opcionais da despesa.
3. **Período válido** inclui `inicio` e `fim` serem datas válidas e `inicio` não ser posterior
   a `fim` (`inicio` igual a `fim` vale), além da `competencia` da PD-5.
4. **Valor zero depois de arredondado** é inválido (0,004 e −0,004 viram 0,00): é a leitura
   da seção 8, passo 1, tornada explícita nos critérios de aceite da RN-011 e da RN-012.

**Regras e ambiguidades afetadas:**

| Item | Efeito |
|---|---|
| RN-003 | Regra e aceite: `quantidade_diarias` escrito como número inteiro; `2.0` inválido em hospedagem; ignorado em outras categorias |
| RN-006 | Aceite: `em_viagem` presente com `null` ou tipo incorreto invalida a despesa |
| RN-007 | Regra e aceite: `competencia` válida; `inicio` igual a `fim` vale |
| RN-011 | Regra e aceite: empate negativo se afasta do zero; zero depois de arredondar |
| RN-012 | Lista de invalidações, valor ilegível, chave repetida, período válido, lista vazia; novos aceites para cada decisão |
| RN-013 | Aceite: lista vazia |
| AMB-004, AMB-010, AMB-014, AMB-018 | Decisão e justificativa ampliadas |
| AMB-020, AMB-021 | Novas |
| Seções 4.1, 4.2, 7.2, 8, 9 | Campos opcionais, nulos, tabela de casos, validação do arquivo antes do passo 1, critérios |

**Casos de teste da spec afetados** (nenhum teste automatizado existe ainda):

- Seção 7.2, 11 linhas novas: valor ilegível; `em_viagem` ausente, `null` e texto; `descricao` e
  `fornecedor` ausente, `null` e número; `quantidade_diarias` `2` e `2.0` em hospedagem e em
  alimentação; chave repetida; `competencia` inválida; `inicio` igual a `fim`; empate −0,005;
  valor 0,004 e −0,004; lista vazia.
- Seção 9, 7 critérios novos (um por decisão) e três limitações conhecidas novas.
- Exemplo oficial: nenhum valor mudou.

**Tasks afetadas:** nenhuma (`tasks.md` ainda não existe). As futuras devem incluir os casos
acima.

**Impacto esperado na implementação futura:**

- O leitor precisa distinguir campo **ausente** de **`null`** de **tipo incorreto**; o núcleo
  decide a invalidade (RN-012).
- A leitura do JSON deve detectar chave repetida e tratá-la como erro de arquivo (código de
  saída 1).
- `quantidade_diarias` é aceita apenas quando o número foi escrito como inteiro.
- A validação do período (`competencia`, `inicio`, `fim`) ocorre no nível do arquivo, antes
  do passo 1.
- Uma despesa de valor ilegível gera resultado com 0,00 em aprovado e recusado e não soma
  nos totais monetários.
- O arredondamento de negativos usa o valor absoluto (empate afasta do zero).
- O `plan.md` precisa ser atualizado: base na spec 1.2, DT-011 com PD-1 a PD-7 decididos e
  referências em DT-003 e DT-004.

**Custo:** 2 arquivos alterados (`spec.md`, 1.1 → 1.2, e este registro); nenhum retrabalho de
código, tasks ou testes. Tempo não medido.

**Conclusão — confirmação do autor (2026-12-04):**

O autor confirmou as quatro interpretações acima, sem alterações:

1. `quantidade_diarias` é validada somente em despesa de hospedagem; nas demais categorias é
   ignorada, inclusive com `null` ou `2.0`.
2. `colaborador.nome` e `colaborador.centro_custo` são informativos e não são validados para o
   cálculo da política v3.
3. `periodo.inicio` e `periodo.fim` devem ser datas válidas; `inicio` igual a `fim` é
   permitido; `inicio` posterior a `fim` é erro de entrada.
4. Valor que, depois de arredondado, vira zero é recusado com `DADOS_INVALIDOS`.

Até essa data, os quatro constavam como "sujeitos à confirmação". Com a confirmação, PD-1 a
PD-7 estão decididos e **não há item pendente**. Nenhuma decisão nova foi criada.

**Atualização do `plan.md` (2026-12-04):** versão 1.2, baseado na spec 1.2. A DT-011 passou a
mapear cada decisão (PD-1 a PD-7 e as quatro confirmações) para a implementação, sem grupo
pendente; DT-003, DT-004, modelo de dados, estratégia de testes e riscos foram atualizados.
Nenhuma regra ou funcionalidade nova. Custo desta conclusão: 2 arquivos (`plan.md` e este
registro).

**Verificação de consistência entre `spec.md` 1.2, `plan.md` 1.2 e este log (2026-12-04):**
nenhuma contradição de decisão. Duas observações, sem decisão nova, registradas na DT-011
(grupo C) do plano:

1. *Redação da spec.* O parágrafo "Campos opcionais e chaves repetidas" da seção 4.1 e a
   limitação sobre `2.0` na seção 9 citam `quantidade_diarias` sem a restrição "só em
   hospedagem" que a RN-003, a RN-012 e a AMB-021 trazem. A decisão confirmada (confirmação 1)
   prevalece; o ajuste de redação na spec depende de autorização.
2. *Lacuna menor.* A spec não detalha o que fazer com `colaborador.id` `null` ou de tipo
   incorreto, nem com `colaborador` ou `periodo` que não sejam objetos. O plano os trata como
   ausência (erro de entrada), por ser a leitura mais próxima da seção 4.1; a spec pode
   explicitar isso na próxima revisão.

**Complemento — dois esclarecimentos finais (2026-12-04):**

Autorizados pelo autor para resolver as duas observações acima. A versão da spec continua
1.2 (complemento da D-002, sem nova decisão de negócio); o `plan.md` 1.2 não foi alterado.

1. **`quantidade_diarias`.** As seções 4.1 e 9 da spec passaram a dizer explicitamente que o
   campo só é lido e validado em hospedagem; nas demais categorias é ignorado, inclusive
   `null` e `2.0`. RN-003, RN-012, AMB-004 e AMB-021 não mudaram. Resolve a observação 1.
2. **Estrutura de entrada.** `colaborador` e `periodo` devem ser objetos JSON;
   `colaborador.id` é obrigatório e deve ser texto (tipo do contrato, seção 4.1).
   Ausência, `null` ou tipo incorreto de `colaborador.id`, e `colaborador` ou `periodo` com
   estrutura inválida, são erro de arquivo (sem resultado, código de saída 1). Spec alterada em
   4.1 (duas linhas novas na tabela), RN-012 (regra e aceite), 7.2 (duas linhas novas), seção 8,
   seção 9 (critério e limitação). Resolve a observação 2.

**Regras afetadas:** RN-003 (só redação), RN-012. **Casos de teste novos:** `colaborador`/`periodo`
não objeto; `colaborador.id` ausente, `null` e numérico; `quantidade_diarias` `null`/`2.0` em
alimentação (já existia). **Tasks afetadas:** nenhuma (ainda não existem).
**Impacto no `plan.md`:** nenhuma mudança necessária; a DT-011 (grupo C, item 2) já adotava
exatamente esse comportamento, e agora ele deixa de ser leitura do plano e passa a ser texto da
spec. O plano pode, numa próxima revisão, trocar "leitura mais próxima" por citação da RN-012.
**Custo:** 2 arquivos (`spec.md` e este registro).

---

## D-001 — Nota fiscal antes de duplicatas e tratamento de `id` repetido · `2026-12-01`

**Data da decisão:** 2026-12-01.

**Gatilho:** revisão da `spec.md` 1.0 (primeiro rascunho completo) antes da aprovação.
Ao escrever a 1.0, o Claude deixou duas lacunas explicitamente marcadas na seção 10
para revisão: **P-04** (a duplicata era detectada antes da nota fiscal, então uma
despesa recusada por falta de nota podia ser a "primeira ocorrência" e fazer com que
uma cópia comprovada fosse recusada como duplicata) e **P-14** (`id` de despesa repetido
não era tratado). O autor decidiu as duas e aceitou as demais decisões provisórias.

**Contexto — `spec.md` de 1.0 para 1.1.** A 1.0 existia apenas como rascunho na mesma
sessão de trabalho; ainda não havia `plan.md`, `tasks.md`, código nem testes preenchidos
(só os esqueletos do template). A 1.1 foi aprovada pelo autor em 2026-12-01.

**O que mudou na spec:**

1. **Ordem das regras (seção 8).** De: validação → competência/categoria →
   **duplicatas → nota fiscal** → viagem e limite → saldo → registro.
   Para: validação → competência/categoria → **nota fiscal → duplicatas** → viagem e
   limite → saldo → registro. Os passos 5 a 7 mantêm a numeração. A detecção de
   duplicatas passou a considerar só despesas que já passaram na nota fiscal (RN-008,
   AMB-011, AMB-015).
2. **`id` repetido (RN-012, AMB-018).** De: não especificado (P-14, fora de escopo).
   Para: a primeira ocorrência do `id` reserva o identificador; cada ocorrência
   seguinte é recusada com `DADOS_INVALIDOS`, e o resultado mantém uma entrada para cada
   item do arquivo (RN-013). A verificação é o primeiro item do passo 1.
3. **Decisões provisórias da seção 10 aceitas e movidas para a seção 6** como
   AMB-004, 005, 009, 010, 011, 012, 013, 018 e 019, com justificativa; marcações
   `[REVISAR]` removidas; a seção 10 passou a registrar apenas que não há decisão pendente.
4. **Critérios de aceite** de RN-008, RN-012 e RN-013 reescritos; dois critérios novos
   na seção 9; limitações conhecidas atualizadas.

**Confirmações do autor:**

1. **`tem_nota_fiscal` não participa do critério de duplicidade.** Despesas
   equivalentes (mesma data, categoria, fornecedor, descrição e valor) podem ser
   duplicatas mesmo que esse campo seja diferente, desde que tenham passado pelas
   validações anteriores (passos 1 a 3).
2. **`id` repetido é inválido, e a primeira ocorrência reserva o identificador mesmo
   que seja recusada por outro problema.** As seguintes são recusadas com
   `DADOS_INVALIDOS`, qualquer que seja o conteúdo, inclusive se idênticas à primeira.
3. **O código `DADOS_INVALIDOS` é reaproveitado para `id` repetido**, com descrição clara
   do problema (cita a posição da primeira ocorrência). Nenhum código novo foi criado.

**Por quê (justificativas de negócio):**

- *Nota fiscal antes das duplicatas.* A regra de duplicatas existe para não pagar duas
  vezes a mesma despesa. Se a primeira ocorrência nunca será paga (falta de
  comprovante), não há pagamento duplo a evitar, e recusar a cópia comprovada puniria o
  colaborador por um problema que já foi resolvido na outra via. Também deixa o motivo
  da recusa mais útil: "falta nota" é acionável; "duplicata de uma despesa também
  recusada" não é.
- *`tem_nota_fiscal` fora do critério.* Duplicidade é sobre a despesa, não sobre o
  comprovante. Se o campo entrasse no critério, uma despesa de até R$ 100,00 (que não
  exige nota) poderia ser paga duas vezes bastando alternar o campo.
- *`id` repetido como inválido.* O `id` é a referência pela qual o colaborador e o
  financeiro identificam a despesa; com dois itens com o mesmo `id`, não se sabe qual é
  o "verdadeiro". Escolher pela ordem do arquivo é determinístico e coerente com as
  demais regras (saldo, duplicata).
- *A primeira ocorrência reserva o `id` mesmo se recusada.* Evita que o destino de uma
  despesa dependa do resultado de outra e mantém a verificação independente do restante
  do cálculo: o `id` é conferido no passo 1, antes de qualquer regra de negócio.
- *Reaproveitar `DADOS_INVALIDOS`.* `id` repetido é um problema de qualidade do dado, não
  de regra de reembolso; criar um código novo seria acrescentar funcionalidade sem
  necessidade.

**O que isso invalidou:**

- As decisões provisórias P-04 (duplicata antes da nota) e P-14 (`id` repetido fora de
  escopo) da 1.0 deixam de valer.
- A ordem da 1.0 na seção 8 e na AMB-015.
- Nenhum código, task ou teste existente foi invalidado, porque ainda não existem.

**Regras da spec afetadas:**

| Regra / ambiguidade | Efeito |
|---|---|
| RN-008 (duplicatas) | Reescrita: o critério passa a valer só entre despesas que passaram nos passos 1 a 3; `tem_nota_fiscal` fora do critério; novos casos de aceite com cópias de `d-004`. |
| RN-005 (nota fiscal) | Texto igual; passa a vir antes de RN-008 na ordem. |
| RN-012 (validação) | Nova condição de `id` repetido e casos de aceite. |
| RN-013 (integridade) | Uma entrada de resultado por item do arquivo, inclusive com `id` repetido. |
| AMB-011, AMB-015 | Ordem e justificativa atualizadas. |
| AMB-018, AMB-019 | Novas. |
| Seções 4.2, 7.2, 8, 9 e 10 | Atualizadas (descrição de `DADOS_INVALIDOS`, casos novos, nova ordem, critérios, limitações). |

**Casos de teste da spec afetados** (nenhum teste automatizado existe ainda):

- Seção 7.2, novos: duas cópias de `d-004`, primeira sem nota e segunda com nota (a
  primeira é recusada por `NOTA_FISCAL_AUSENTE`; a segunda recebe 80,00); as mesmas cópias
  com a ordem invertida (a segunda é recusada por `NOTA_FISCAL_AUSENTE`, não por
  `DUPLICATA`); dois itens com o `id` `d-006` e conteúdo diferente; `d-007` com o `id`
  `d-006` e conteúdo idêntico (`DADOS_INVALIDOS`, não `DUPLICATA`); três itens com o mesmo
  `id`.
- Seção 7.1: `d-007` continua recusado como `DUPLICATA` (passa na nota, que não exige
  para 54,90); nenhum valor do exemplo oficial mudou.
- **Totais do exemplo oficial, recalculados e inalterados:** aprovado 585,43; recusado
  1276,41; estornos ignorados −45,00; 3 aprovadas integralmente, 4 parcialmente, 7 recusadas.

**Tasks afetadas:** nenhuma (ainda não existem). As futuras devem refletir esta decisão.

**Impacto esperado na implementação futura:**

- O `plan.md` deve representar a ordem da seção 8 como sequência explícita e testável;
  a posição de nota fiscal e duplicatas é a que mais muda o resultado.
- A conferência de `id` repetido acontece antes de qualquer regra de negócio e usa a
  posição no arquivo; o `id` fica reservado mesmo se a primeira ocorrência for recusada
  depois.
- A detecção de duplicatas opera apenas sobre as despesas que sobreviveram à nota
  fiscal e não olha `tem_nota_fiscal`, `em_viagem` nem `quantidade_diarias`.
- A saída tem sempre um resultado por despesa da entrada, mesmo com `id` repetidos;
  quem consome o resultado deve usar a posição, e não o `id`, para distinguir itens.
- Os testes devem citar `RN-008`, `RN-012` e `RN-013` e cobrir a ordem entre nota fiscal
  e duplicatas, que é onde um erro de implementação seria silencioso.

**Pendências decorrentes (exigiam edição da `spec.md`; ambas resolvidas em 2026-12-01):**

1. **[RESOLVIDA]** A seção 7.2 e os critérios de aceite da RN-012 não tinham um caso em que a
   primeira ocorrência do `id` é **recusada por outro motivo** (por exemplo, fora do período)
   e a segunda é recusada por `id` repetido. A regra estava escrita, mas faltava o caso que
   verifica a confirmação 2. *Resolução:* caso de aceite acrescentado à RN-012 e linha
   correspondente na seção 7.2 da spec 1.1 (`id` `d-008` repetido: primeira
   `FORA_DA_COMPETENCIA`, segunda `DADOS_INVALIDOS`).
2. **[RESOLVIDA]** O cabeçalho da `spec.md` ainda dizia "revisada, aguardando aprovação final";
   devia registrar a versão 1.1 como aprovada. *Resolução:* cabeçalho da spec 1.1 passou a
   `Status: Aprovada`.

**Custo:** 1 arquivo de spec revisado integralmente (`spec.md`, 1.0 → 1.1) mais este
registro; nenhum retrabalho de código, tasks ou testes. Tempo não medido.
