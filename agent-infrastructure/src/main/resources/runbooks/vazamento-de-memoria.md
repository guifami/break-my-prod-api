# Vazamento de memória em cache sem limite

Sintomas: o número de entradas do cache e a memória retida só crescem, os logs mostram zero remoções e as pausas de garbage collection aumentam até um OutOfMemoryError.

Como confirmar: compare a quantidade de entradas com a de usuários ativos. Leia o código do cache e procure por um mapa sem tamanho máximo, sem expiração e sem remoção.

Mitigação: esvaziar o cache. Os usuários perdem itens temporários, mas o serviço continua no ar.

Correção definitiva: limitar o tamanho do cache e remover a entrada mais antiga, por exemplo com LinkedHashMap e removeEldestEntry.
