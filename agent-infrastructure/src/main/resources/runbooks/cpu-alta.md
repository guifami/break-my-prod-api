# Uso de CPU alto e constante

Sintomas: CPU perto de 100% por vários minutos, latência alta e threads em estado RUNNABLE.

Como confirmar: tire três thread dumps com alguns segundos de intervalo e procure o mesmo método no topo da pilha. Expressões regulares com retrocesso e laços sem saída são causas comuns.

Mitigação: reduzir o tráfego para a instância e reiniciá-la.

Correção definitiva: trocar o algoritmo e limitar o tamanho da entrada.
