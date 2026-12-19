# Certificado TLS expirado

Sintomas: erro PKIX ou "certificate has expired" em todas as chamadas para um mesmo endereço, começando em um horário exato.

Como confirmar: consulte a data de validade do certificado apresentado pelo servidor.

Mitigação: instalar o certificado renovado e recarregar o proxy.

Correção definitiva: automatizar a renovação e alertar 14 dias antes do vencimento.
