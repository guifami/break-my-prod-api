# Disco cheio

Sintomas: erro "No space left on device", falha ao gravar logs e banco de dados em modo somente leitura.

Como confirmar: verifique o uso de cada partição e os maiores diretórios. Logs sem rotação costumam ser os culpados.

Mitigação: apagar logs antigos já arquivados.

Correção definitiva: configurar rotação e retenção de logs e criar um alerta em 80% de uso.
