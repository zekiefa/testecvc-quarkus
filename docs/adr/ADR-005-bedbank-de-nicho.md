# ADR-005 — Bedbank de nicho: estoque no broker, comissão de 12%, multi-tenant por agência

| Campo | Valor |
|---|---|
| Status | Proposta |
| Data | 2026-12-05 |
| Decisores | Time de desenvolvimento + produto |
| Relacionados | [ADR-001](ADR-001-monolito-modular.md) · [ADR-002](ADR-002-fonte-da-verdade.md) · [ADR-003](ADR-003-idempotencia-e-maquina-de-estados.md) · [ADR-004](ADR-004-semantica-da-taxa.md) |
| Substitui | ADR-002 (parte: o broker é apenas feed de catálogo/tarifa) |

## Contexto

O serviço de reservas hoje vende ao hóspede final (B2C) com markup de 11,76% sobre a tarifa líquida do broker (ADR-004). Esse modelo coloca o preço final sistematicamente **acima** do balcão da pousada, a menos que ela nos dê atacado — o que é improvável para uma pousada pequena (canibaliza o canal direto e geralmente viola cláusula de paridade com OTAs).

A oportunidade real que apareceu é vender **para quem vende ao hóspede**: agências de viagem pequenas que hoje reservam por WhatsApp e precisam de uma API/portal próprio. Esse modelo é o **Caminho B** (bedbank de nicho) definido na análise de modelos de distribuição.

Mudanças de negócio que o ADR-005 traz:

| Antes (OTA varejo) | Agora (bedbank de nicho) |
|---|---|
| Cliente = hóspede final | Cliente = agência de viagens (B2B) |
| Receita = markup ao hóspede | Receita = comissão de 12% sobre a venda ao hotel |
| Preço = acima do balcão | Preço = **paridade com o balcão** (sem markup ao hóspede) |
| Um comprador (nós) | Múltiplos compradores (agências) |
| Broker = feed apenas | Broker = **alocador** (possui estoque, aceita hold/confirm) |
| Não há faturamento | Faturamento mensal por agência (pagamento a prazo) |

## Decisão

1. **Modelo de receita: comissão de 12% (1200 bps) sobre a tarifa líquida, paga pelo hotel/agência.**
   - `booking.fee-bps` passa para **0** (sem markup ao hóspede; preço em paridade com o balcão).
   - Nova configuração `booking.commission-bps` = **1200** (12,00%).
   - A comissão é registrada na reserva (`commission_amount`, `commission_currency`) e faturada mensalmente por agência. O hóspede paga o mesmo preço que pagaria diretamente na pousada.

2. **O broker passa a ser alocador (ADR-002 revisado).**
   - O broker **possui estoque** e expõe `hold` (bloqueio temporário de quarto/noite) e `confirm` (conversão do hold em reserva firme).
   - O serviço de reservas deixa de ser dono do estoque; ele delega disponibilidade e hold ao broker via contrato v2.
   - O inventário local (`room_inventory`) é mantido como **espelho de reconciliação**, não como fonte da verdade de estoque.

3. **Multi-tenant por agência.**
   - Cada agência é um `tenant` com `api_key` isolada, escopo de leitura/escrita, e limite de rate por minuto.
   - Tudo que sai da API carrega o `tenant_id` da chave autenticante; reservas, holds e faturas são particionados por agência.
   - Não há compartilhamento de estoque entre agências: cada uma tem seus próprios holds.

4. **Contrato OpenAPI v2 para agências.**
   - `/v2/quotes`, `/v2/holds`, `/v2/holds/{id}/confirm`, `/v2/bookings`, `/v2/invoices`.
   - Autenticação por `X-Api-Key` (não mais JWT de usuário final).
   - Erros RFC 7807 mantidos.

5. **Faturamento a prazo.**
   - Fatura mensal por agência (somatório das comissões do mês).
   - Prazo de pagamento negociado por agência (default 30 dias); status da fatura: `em_aberto`, `paga`, `vencida`, `cancelada`.

## Alternativas descartadas

| Alternativa | Por que foi descartada |
|---|---|
| **Manter OTA varejo (markup ao hóspede)** | Preço acima do balcão = sem demanda orgânica; exige marketing e marca que não temos. |
| **Multi-tenant depois, quando houver segunda agência** | O modelo de dados (tenant_id em tudo) é mais barato de fazer agora do que refatorar 6 tabelas depois. |
| **Broker continua feed-only e nós guardamos estoque** | Invalida a proposta de valor para a agência (ela quer ver estoque real do hotel, não nosso espelho). |
| **Pagamento online logo no M5** | Adiciona gateway, estorno, chargeback e PCI — complexidade desnecessária para validar demanda. "Pagar na pousada" ou Pix manual basta no início. |

## Consequências

**Positivas**
- Preço em paridade com o balcão: a pousada não perde canal direto, o hóspede não paga mais por usar a API.
- Receita previsível (comissão recorrente por reserva confirmada).
- Multi-tenant isola agências: erro de uma não vaza dados da outra.
- Faturamento a prazo alinha fluxo de caixa da agência com o recebimento do hóspede.

**Negativas / custos aceitos**
- **Risco de crédito**: a agência pode não pagar a fatura. Mitigação: limite de crédito por agência e bloqueio de novas reservas quando fatura vencida.
- **Consistência eventual entre nosso espelho e o estoque do broker**: hold/confirm no broker é fonte; reconcilia periodicamente.
- Complexidade operacional maior (faturamento, extrato, suporte B2B).

## Riscos e mitigação

| Risco | Mitigação |
|---|---|
| Agência não paga fatura | Limite de crédito por agência; bloquear novos holds quando fatura vencida > 30 dias |
| Estoque do broker diverge do nosso espelho | Reconciliação noturna por tenant; alerta quando divergência > 0 |
| Uma agência consome toda a capacidade (ruído vizinho) | Rate limit por tenant + quota de holds simultâneos |
| Broker fica fora do ar | 503 explícito; holds existentes respeitados; não aceitar novos holds |

## Gatilhos de revisão

1. Precisar de **mais de um fornecedor** de hotel para a mesma agência (fan-out).
2. Uma agência pedir **estoque exclusivo** (allotment privado) — vira decisão de precificação diferente.
3. Volume > 100 reservas/mês por agência — avaliar pagamento online para reduzir inadimplência.
4. Mais de 5 agências ativas — avaliar extrair o serviço de faturamento para um módulo separado.

## Plano de saída

A fronteira é a camada anticorrupção do broker (`BrokerCatalog`) mais o `tenant_id` nas tabelas. Voltar ao modelo B2C é: desligar multi-tenant, restaurar `fee-bps`, e fazer o serviço de reservas ser dono do estoque novamente (como era no ADR-002). O broker continua existindo como feed de tarifas.

## Referências

- tutorial:30 — contrato > protocolo; API externa = estabilidade (base para o contrato v2).
- tutorial:34 — árvore de decisão tecnológica: estágio do produto define o número de componentes; aqui, um comprador (agência) justifica multi-tenant leve.
- tutorial:11 — consistência entre fronteiras: reconciliação de estoque em vez de assumir consistência remota.
- `docs/ai/capabilities.md` — IDs `RES-..` e `R-..` do serviço de reservas; novos IDs `BDB-..` para o bedbank.
