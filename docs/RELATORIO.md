# Relatório — Desafio SDD

**Aluno:** `<nome>` · **Repositório:** `<link>` · **Data:** `<data>`

> Isto não é redação. São **evidências**. Toda afirmação deve vir acompanhada de
> arquivo, hash de commit ou trecho de sessão exportada. Um parágrafo bonito sem
> evidência vale menos que uma frase curta com um hash.
>
> Vale 20 dos 100 pontos, e é a seção que mais separa notas.

---

## Delegação

*O que você fez, o que o Claude fez, e por que dividiu assim.*

**A divisão:**

| Atividade | Quem | Por quê |
|---|---|---|
| Identificar ambiguidades | | |
| Decidir as ambiguidades | | |
| Escrever a spec | | |
| Desenhar a arquitetura | | |
| Implementar | | |
| Escrever testes | | |
| Absorver o envelope | | |

**Onde deleguei e me arrependi:**

**Onde não deleguei e deveria ter delegado:**

**Usei subagentes / skills / MCP / hooks?** <se sim: o quê, como configurou,
valeu a pena. Se não: por que não.>

---

## Descrição

*Como você transformou requisito ambíguo em requisito verificável.*

Pegue **um** requisito ambíguo da política do RH e mostre a evolução:

**Versão 1 (minha primeira escrita):**
> ```
> <cole>
> ```

**Versão final:**
> ```
> <cole>
> ```

**O que estava ambíguo:**

**Como percebi:** <testando? o Claude perguntou? bateu o olho no JSON de exemplo
e não soube dizer qual era a resposta certa?>

**Commit da mudança:** `<hash>`

---

## Discernimento

*Onde o Claude errou e você pegou.*

> **Sem um caso concreto e verificável, esta seção vale zero.** Não existe projeto
> de dois dias em que o modelo acertou tudo. A ausência do caso não prova que o
> modelo foi perfeito — prova que ninguém estava conferindo.

### Caso 1

**O que ele propôs:**

**Por que estava errado:**

**Como eu detectei:** <li o diff? o teste quebrou? só percebi dias depois?
"como detectei" é a informação mais útil deste relatório inteiro>

**O que eu fiz:**

**Onde está a evidência:** `docs/sessions/<arquivo>`, trecho `<...>`

### Caso 2 *(opcional)*

**Padrão que eu notei:** <em que tipo de tarefa ele erra mais? teve um sinal
recorrente que passou a te deixar em alerta?>

---

## Diligência

*O que você verificou antes de aceitar.*

**Meu procedimento de verificação:** <o que você de fato fazia — não o que
deveria ter feito>

**Li o diff inteiro em que porcentagem das entregas?** <seja honesto; a
honestidade aqui vale ponto e a maquiagem custa>

**O que aceitei sem verificar direito, e o que me custou:**

**Testes: quem escreveu, e como você sabe que eles testam a coisa certa?**
<teste escrito pelo mesmo agente que escreveu o código passa com muita facilidade>

---

## O envelope

*A mudança de requisito do Dia 2.*

**Quantos arquivos toquei na mão:** `<n>`
**Quanto tempo levou:** `<...>`
**Diff de absorção:** `<n> arquivos, +<n>/-<n> linhas` (`git diff <hash-antes> HEAD --stat`)

**Absorveu de graça:** *(rascunho do agente, a confirmar pelo autor; fatos conferíveis no diff)* a ordem
das regras (seção 8) já estava declarada num só lugar (DT-001), então a conversão de moeda entrou como
uma etapa nova da `PassagemA` sem mexer nas outras; o leitor de JSON por tokens virou o `JsonBruto` e
atendeu também aos arquivos de política e de câmbio; os 846 testes do Desafio 1 seguiram passando sem
alterar resultado esperado de regra (quatro testes de contrato foram ajustados, registrados na D-005),
em parte porque construtores antigos foram preservados (a conferir no diff).

**Resistiu:** *(idem)* a `Politica` tinha três limites fixos (alimentação, transporte, hospedagem) e
virou um mapa de `RegraDeCategoria`; `Codigo`, `Despesa` e `ResultadoDespesa` ganharam componentes. Os
testes do Desafio 1 que precisaram mudar estão listados na D-005 (`ModeloTest`, `PropriedadesGeraisTest`,
`LeitorDeEntradaTest` e a linha de uso do `CliTest`), cada um com o motivo registrado antes da alteração.

**Ordem em que fiz:** spec 2.0 → `DECISIONS.md` (D-005, D-006) → tasks T-031 a T-040 → código e testes,
uma task por vez, cada uma com parecer do `sdd-reviewer` antes de ser marcada `[x]`. Nenhum commit foi feito
pelo agente; os timestamps dos commits virão dos commits manuais do autor.

**Se eu tivesse escrito a spec original sabendo desta mudança:**

**O que a spec me poupou, em concreto:**

---

## Fechamento

**Para qual tamanho de projeto isto valeu a pena?**

**Para qual não valeria?**

**O que eu faria diferente:**

**A coisa mais desconfortável que aprendi sobre como eu trabalho com IA:**
