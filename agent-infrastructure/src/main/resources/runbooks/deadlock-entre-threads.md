# Deadlock entre threads por ordem de locks

Sintomas: jvm.threads.deadlocked maior que zero, operações que nunca terminam e CPU baixa. No thread dump, cada thread está em WAITING por um lock que a outra segura.

Como confirmar: leia o código que adquire dois locks. Se a ordem depende dos argumentos, duas chamadas em sentidos opostos se bloqueiam para sempre.

Mitigação: interromper as threads travadas. Funciona quando a espera usa lockInterruptibly.

Correção definitiva: adquirir os locks sempre na mesma ordem global, por exemplo pelo nome do recurso, ou usar tryLock com tempo limite.
