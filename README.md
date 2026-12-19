# Quebre minha produção

Um sistema Java de verdade que qualquer pessoa pode derrubar, e agentes de IA que investigam, acham a causa e propõem a correção ao vivo.

O visitante escolhe uma sala da loja e quebra. A loja passa a vazar memória, travar threads, perder conexões de banco ou esperar para sempre por um gateway. Os agentes não são avisados do que quebrou: precisam descobrir pelas métricas, logs, thread dumps e código-fonte. Nada é corrigido sem a aprovação de uma pessoa.

![Tela que pergunta se é deadlock entre threads, com a conversa dos agentes ao lado e os botões para aprovar ou recusar a correção](docs/tela.jpg)

Este é o backend. O front em Angular fica em [break-my-prod-web](https://github.com/guifami/break-my-prod-web).

## Como funciona

```mermaid
flowchart LR
    V[Visitante] -->|quebra| A[Agente]
    A -->|REST com token: injeta a falha| L[Loja de teste]
    A -->|MCP, só leitura: logs, métricas, código| L
    A -->|busca híbrida| R[(Runbooks e postmortems)]
    A -->|API compatível com OpenAI| M[LLM]
    V -->|aprova| A
```

1. **Triagem** classifica o sintoma. Pode usar o modelo pequeno que você mesmo treinou.
2. **Pesquisa** busca runbooks por significado e por palavra (RAG híbrido).
3. **Investigação** pede mais evidências por MCP e conclui citando as fontes.
4. **Revisão** tenta derrubar a conclusão. Se conseguir, a investigação recomeça, em até 3 rodadas.
5. **Código** escreve a correção do código.
6. Uma **pessoa** aprova. O sistema aplica a medida e confere se as métricas voltaram ao normal.
7. Se a IA acertou, o caso vira um postmortem que os agentes consultam nos próximos incidentes.

O placar público compara cada diagnóstico com a causa real. Os números que aparecem nas salas são as métricas da loja naquele momento.

## Rodar na sua máquina

Com Java 17, sem chave e sem Docker:

```bash
./mvnw package -DskipTests
java -jar chaos-lab/target/chaos-lab.jar
java -jar agent-infrastructure/target/break-my-prod-agent.jar
```

Cada `java` em um terminal. Na primeira vez o agente baixa o modelo de embeddings. Depois abra o front ou quebre algo direto:

```bash
curl -X POST localhost:8080/api/incidents -H 'Content-Type: application/json' -d '{"scenario":"DEADLOCK"}'
```

Com Docker, incluindo PostgreSQL e pgvector:

```bash
docker compose up --build --wait
```

## Regras ou LLM

| `AGENT_ENGINE` | O que faz |
|---|---|
| `rules` (padrão) | Agentes determinísticos, sem chave. Servem de referência e de reserva. Não escrevem código. |
| `llm` | Agentes com modelo de linguagem. Se a API falhar ou a cota diária acabar, as regras assumem. |

Para usar o Groq, que tem plano gratuito:

```bash
AGENT_ENGINE=llm LLM_API_KEY=sua-chave java -jar agent-infrastructure/target/break-my-prod-agent.jar
```

Qualquer API compatível com a da OpenAI funciona: mude `LLM_BASE_URL` e `LLM_MODEL`. Todas as opções estão em [.env.example](.env.example).

## Arquitetura

Hexagonal, em módulos Maven. O compilador e testes com ArchUnit impedem dependências no sentido errado.

| Módulo | Conteúdo | Depende de |
|---|---|---|
| `agent-domain` | Incidente, evidências, diagnóstico, regras de transição | Só do JDK |
| `agent-application` | Casos de uso e portas | `agent-domain` |
| `agent-infrastructure` | REST, SSE, MCP, Spring AI, banco, GitHub | Os dois acima |
| `chaos-lab` | A loja que quebra. Processo separado | Nada dos outros |

```bash
./mvnw verify
```

O build falha se a cobertura do JaCoCo ficar abaixo de 100% em instruções, ramos, linhas, métodos ou classes, sem exclusões.

## Tecnologias

| Tecnologia | Uso |
|---|---|
| Java 17 e Spring Boot 4 | Agentes, API e a loja que quebra |
| Spring AI 2 | Modelos de linguagem, embeddings e MCP |
| MCP | Os agentes leem a loja, e outros assistentes leem os agentes |
| PostgreSQL com pgvector e Flyway | Incidentes e busca por significado |
| Modelo em ONNX | Embeddings gerados na própria máquina |
| LoRA, GGUF e Ollama | Triagem com um modelo pequeno treinado aqui |
| Server-Sent Events | A investigação chega ao site enquanto acontece |
| Micrometer e Prometheus | Métricas da loja |
| JUnit, ArchUnit e JaCoCo | Testes, limites entre os módulos e cobertura |
| Docker e GitHub Actions | Ambiente completo e testes a cada envio |

## Segurança

- O LLM só recebe ferramentas de leitura. Injetar falhas e corrigir exige um token que ele nunca vê.
- A correção em produção vem de uma lista fechada de ações, não de texto gerado.
- O código gerado nunca é executado. Vira um pull request, e só o dono do projeto pode abri-lo.
- Segredos e e-mails são removidos das evidências antes de ir para o modelo.
- Conclusões que citam fontes inexistentes são recusadas.
- A loja roda sem internet, sem disco e com memória limitada, e volta sozinha se cair.

## Avaliar os agentes

Com os serviços rodando, este comando quebra cada cenário de verdade e mede acerto, recuperação, tokens e tempo:

```bash
python3 evals/evaluate.py --rounds 3 --min-accuracy 0.9
```

No modo `rules` o acerto é de 100%, e isso não diz nada sobre IA: as regras foram escritas para essas quatro falhas. O número que interessa é o do modo `llm`.

## Fine-tuning

[fine-tuning/triage.ipynb](fine-tuning/triage.ipynb) treina um modelo de 0,5 bilhão de parâmetros com LoRA em uma GPU gratuita do Colab ou do Kaggle, compara com o original e gera um GGUF.

Os dados são sintéticos: 2.000 exemplos de treino e 200 de teste, com frases e serviços diferentes entre os dois. Por isso, confirme o ganho também com `evals/evaluate.py`, que usa falhas reais.

Para usar o modelo treinado, copie o arquivo para `fine-tuning/output/triage.gguf`, descomente as linhas `TRIAGE_` do `.env` e rode:

```bash
docker compose --profile triage up -d
docker compose exec triage-model ollama create break-my-prod-triage -f /fine-tuning/Modelfile
```

## MCP aberto

O agente também é um servidor MCP, em `/mcp`. Conecte o seu assistente e pergunte sobre os incidentes. As ferramentas são só de leitura: `list_incidents`, `get_incident`, `search_knowledge` e `get_scoreboard`.

## Limites conhecidos

- São quatro tipos de falha. Fora deles, a resposta correta dos agentes é dizer que não sabem.
- Um incidente por vez: quem chega depois assiste ao que está em andamento.
- A cota gratuita do LLM é compartilhada por todos os visitantes. Um incidente usa perto de 5 chamadas, e o Groq dava 100 por dia ao `gpt-oss-120b` em dezembro de 2026: cerca de 20 incidentes. Quando a cota acaba, as regras assumem.
- O agente usa perto de 1,4 GB de memória, quase tudo para gerar embeddings sem depender de outro serviço. Com `EMBEDDINGS=hosted` e `EMBEDDING_MODEL`, eles vêm da mesma API do LLM e o agente cabe em 512 MB com `-Xmx160m`. Se ela falhar, a busca segue só por palavras.
