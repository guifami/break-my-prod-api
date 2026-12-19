# Vazamento de conexões do banco de dados

Sintomas: erro "Connection is not available, request timed out" do HikariCP, conexões ativas iguais ao máximo do pool e nenhuma ociosa, mesmo com pouco tráfego.

Como confirmar: procure nos logs um erro de SQL pouco antes do esgotamento. Leia o código e verifique se a conexão é fechada também quando o comando falha.

Mitigação: reciclar o pool de conexões. Transações em andamento são perdidas.

Correção definitiva: usar try-with-resources para Connection e PreparedStatement.
