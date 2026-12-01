# Log de Decisões e Mudanças de Spec

> Uma entrada **toda vez** que a spec mudar. Este arquivo é a prova de que a spec
> foi tratada como artefato vivo e não como cerimônia de abertura.
>
> Spec que não muda em dois dias é spec que ninguém consultou. Mudança não é
> demérito — mudança não registrada é.

Ordem cronológica inversa: a mais recente primeiro.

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

**Pendências decorrentes (exigem edição da `spec.md`, ainda não autorizada):**

1. A seção 7.2 e os critérios de aceite da RN-012 não têm um caso em que a primeira
   ocorrência do `id` é **recusada por outro motivo** (por exemplo, fora do período) e a
   segunda é recusada por `id` repetido. A regra está escrita, mas falta o caso que
   verifica a confirmação 2.
2. O cabeçalho da `spec.md` ainda diz "revisada, aguardando aprovação final"; deve passar a
   registrar a versão 1.1 como aprovada.

**Custo:** 1 arquivo de spec revisado integralmente (`spec.md`, 1.0 → 1.1) mais este
registro; nenhum retrabalho de código, tasks ou testes. Tempo não medido.
