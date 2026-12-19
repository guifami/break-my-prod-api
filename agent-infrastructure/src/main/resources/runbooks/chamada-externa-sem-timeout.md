# Chamada externa sem timeout

Sintomas: todos os workers ocupados, fila crescendo e nenhuma confirmação nos logs. O thread dump mostra workers em WAITING dentro de CompletableFuture.get.

Como confirmar: leia o código que espera a resposta do serviço externo e procure por uma espera sem limite de tempo.

Mitigação: cancelar as chamadas pendentes e liberar os workers.

Correção definitiva: definir um tempo limite em toda espera por rede, por exemplo get(2, TimeUnit.SECONDS), e tratar TimeoutException.
