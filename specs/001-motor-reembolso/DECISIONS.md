# Log de Decisões e Mudanças de Spec

> Uma entrada **toda vez** que a spec mudar. Este arquivo é a prova de que a spec
> foi tratada como artefato vivo e não como cerimônia de abertura.
>
> Spec que não muda em dois dias é spec que ninguém consultou. Mudança não é
> demérito — mudança não registrada é.

Ordem cronológica inversa: a mais recente primeiro.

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
