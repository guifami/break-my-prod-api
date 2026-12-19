# Consulta lenta no banco

Sintomas: latência alta só em algumas telas e tempo de consulta crescendo junto com a tabela. O pool ainda tem conexões ociosas.

Como confirmar: rode EXPLAIN ANALYZE e procure leitura sequencial em tabelas grandes.

Mitigação: reduzir o limite de registros por página.

Correção definitiva: criar o índice que atende ao filtro e à ordenação.
