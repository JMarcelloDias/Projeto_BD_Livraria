-- ============================================================================
-- 05_consultas_olap.sql
-- Consultas OLAP no modelo estrela e comparativo OLTP x estrela x floco
-- ============================================================================

-- O1. Roll-up: receita por ano > trimestre > mês
SELECT t.ano,
       t.trimestre,
       t.mes,
       COUNT(DISTINCT f.num_venda)  AS vendas,
       SUM(f.quantidade)            AS livros_vendidos,
       SUM(f.valor_liquido)         AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_tempo t ON t.sk_tempo = f.sk_tempo
GROUP BY ROLLUP (t.ano, t.trimestre, t.mes)
ORDER BY t.ano, t.trimestre, t.mes;

-- O2. Roll-up: receita por região > estado > loja
SELECT CASE WHEN GROUPING(lj.regiao) = 1 THEN 'TOTAL GERAL' ELSE lj.regiao END AS regiao,
       CASE WHEN GROUPING(lj.estado) = 1 AND GROUPING(lj.regiao) = 0
            THEN 'Subtotal região' ELSE lj.estado END                           AS estado,
       CASE WHEN GROUPING(lj.nome) = 1 AND GROUPING(lj.estado) = 0
            THEN 'Subtotal estado' ELSE lj.nome END                             AS loja,
       SUM(f.valor_bruto)    AS receita_bruta,
       SUM(f.desconto)       AS desconto,
       SUM(f.valor_liquido)  AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_loja lj ON lj.sk_loja = f.sk_loja
GROUP BY ROLLUP (lj.regiao, lj.estado, lj.nome)
ORDER BY GROUPING(lj.regiao), lj.regiao, GROUPING(lj.estado), lj.estado,
         GROUPING(lj.nome), lj.nome;

-- O3. Drill-down: departamento > categoria
SELECT l.departamento,
       l.categoria,
       SUM(f.quantidade)     AS livros_vendidos,
       SUM(f.valor_liquido)  AS receita_liquida,
       ROUND(100.0 * SUM(f.valor_liquido)
             / SUM(SUM(f.valor_liquido)) OVER (PARTITION BY l.departamento), 1) AS pct_no_departamento
FROM dw.fato_venda f
JOIN dw.dim_livro l ON l.sk_livro = f.sk_livro
GROUP BY l.departamento, l.categoria
ORDER BY l.departamento, receita_liquida DESC;

-- O4. Drill-down: loja física > vendedor (2025)
SELECT lj.nome                       AS loja,
       v.nome                        AS vendedor,
       v.cargo,
       COUNT(DISTINCT f.num_venda)   AS vendas,
       SUM(f.valor_liquido)          AS receita_liquida,
       ROUND(SUM(f.valor_liquido) / COUNT(DISTINCT f.num_venda), 2) AS ticket_medio
FROM dw.fato_venda f
JOIN dw.dim_loja     lj ON lj.sk_loja    = f.sk_loja
JOIN dw.dim_vendedor v  ON v.sk_vendedor = f.sk_vendedor
JOIN dw.dim_tempo    t  ON t.sk_tempo    = f.sk_tempo
WHERE lj.tipo_canal = 'FISICA'
  AND t.ano = 2025
GROUP BY lj.nome, v.nome, v.cargo
ORDER BY lj.nome, receita_liquida DESC;

-- O5. Slice: ano = 2025, loja x departamento
SELECT COALESCE(lj.nome, 'Todas as lojas')          AS loja,
       COALESCE(l.departamento, 'Todos os deptos')  AS departamento,
       SUM(f.quantidade)                            AS livros_vendidos,
       SUM(f.valor_liquido)                         AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_tempo t  ON t.sk_tempo  = f.sk_tempo
JOIN dw.dim_loja  lj ON lj.sk_loja  = f.sk_loja
JOIN dw.dim_livro l  ON l.sk_livro  = f.sk_livro
WHERE t.ano = 2025
GROUP BY CUBE (lj.nome, l.departamento)
ORDER BY GROUPING(lj.nome), lj.nome, GROUPING(l.departamento), receita_liquida DESC;

-- O6. Slice: canal ONLINE, receita por cidade do cliente
SELECT c.regiao,
       c.estado,
       c.cidade,
       COUNT(DISTINCT c.id_origem)   AS clientes,
       COUNT(DISTINCT f.num_venda)   AS pedidos,
       SUM(f.valor_liquido)          AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_loja    lj ON lj.sk_loja    = f.sk_loja
JOIN dw.dim_cliente c  ON c.sk_cliente  = f.sk_cliente
WHERE lj.tipo_canal = 'ONLINE'
GROUP BY c.regiao, c.estado, c.cidade
ORDER BY receita_liquida DESC;

-- O7. Dice: Tecnologia e Negócios x Sudeste x 2026
SELECT t.trimestre,
       l.departamento,
       l.categoria,
       SUM(f.quantidade)     AS livros_vendidos,
       SUM(f.valor_liquido)  AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_tempo t  ON t.sk_tempo = f.sk_tempo
JOIN dw.dim_livro l  ON l.sk_livro = f.sk_livro
JOIN dw.dim_loja  lj ON lj.sk_loja = f.sk_loja
WHERE l.departamento IN ('Tecnologia', 'Negócios')
  AND lj.regiao = 'Sudeste'
  AND t.ano = 2026
GROUP BY t.trimestre, l.departamento, l.categoria
ORDER BY t.trimestre, l.departamento, receita_liquida DESC;

-- O8. Dice: lojas físicas x fim de semana x Pix ou cartão
SELECT lj.nome               AS loja,
       t.dia_semana,
       p.descricao           AS pagamento,
       COUNT(DISTINCT f.num_venda)  AS vendas,
       SUM(f.valor_liquido)         AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_tempo     t  ON t.sk_tempo     = f.sk_tempo
JOIN dw.dim_loja      lj ON lj.sk_loja     = f.sk_loja
JOIN dw.dim_pagamento p  ON p.sk_pagamento = f.sk_pagamento
WHERE lj.tipo_canal = 'FISICA'
  AND t.fim_de_semana
  AND p.forma_pagamento IN ('PIX', 'CARTAO_CREDITO')
GROUP BY lj.nome, t.num_dia_semana, t.dia_semana, p.descricao
ORDER BY lj.nome, t.num_dia_semana, p.descricao;

-- O9. Pivot: departamento x ano
SELECT l.departamento,
       SUM(f.valor_liquido) FILTER (WHERE t.ano = 2024) AS receita_2024,
       SUM(f.valor_liquido) FILTER (WHERE t.ano = 2025) AS receita_2025,
       SUM(f.valor_liquido) FILTER (WHERE t.ano = 2026) AS receita_2026,
       ROUND(100.0 * (SUM(f.valor_liquido) FILTER (WHERE t.ano = 2026)
                    - SUM(f.valor_liquido) FILTER (WHERE t.ano = 2025))
             / NULLIF(SUM(f.valor_liquido) FILTER (WHERE t.ano = 2025), 0), 1) AS var_pct_2026_2025,
       SUM(f.valor_liquido) AS receita_total
FROM dw.fato_venda f
JOIN dw.dim_tempo t ON t.sk_tempo = f.sk_tempo
JOIN dw.dim_livro l ON l.sk_livro = f.sk_livro
GROUP BY l.departamento
ORDER BY receita_total DESC;

-- O10. Pivot: loja x forma de pagamento (%)
SELECT lj.nome        AS loja,
       lj.tipo_canal,
       ROUND(100.0 * SUM(f.valor_liquido) FILTER (WHERE p.forma_pagamento = 'PIX')            / SUM(f.valor_liquido), 1) AS pct_pix,
       ROUND(100.0 * SUM(f.valor_liquido) FILTER (WHERE p.forma_pagamento = 'CARTAO_CREDITO') / SUM(f.valor_liquido), 1) AS pct_cartao,
       ROUND(100.0 * SUM(f.valor_liquido) FILTER (WHERE p.forma_pagamento = 'BOLETO')         / SUM(f.valor_liquido), 1) AS pct_boleto,
       ROUND(100.0 * SUM(f.valor_liquido) FILTER (WHERE p.forma_pagamento = 'DINHEIRO')       / SUM(f.valor_liquido), 1) AS pct_dinheiro,
       SUM(f.valor_liquido) AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_loja      lj ON lj.sk_loja     = f.sk_loja
JOIN dw.dim_pagamento p  ON p.sk_pagamento = f.sk_pagamento
GROUP BY lj.nome, lj.tipo_canal
ORDER BY lj.tipo_canal, receita_liquida DESC;

-- T1-OLTP: receita por ano, departamento e estado (4 junções)
SELECT EXTRACT(YEAR FROM v.data_hora)::INT             AS ano,
       c.departamento,
       UPPER(TRIM(lj.estado))                          AS estado,
       SUM(iv.quantidade)                              AS quantidade,
       SUM(iv.quantidade * iv.preco_unitario - iv.desconto) AS receita_liquida
FROM public.item_venda iv
JOIN public.venda     v  ON v.id  = iv.venda_id
JOIN public.livro     l  ON l.id  = iv.livro_id
JOIN public.categoria c  ON c.id  = l.categoria_id
JOIN public.loja      lj ON lj.id = v.loja_id
GROUP BY 1, 2, 3
ORDER BY 1, 2, 3;

-- T1-ESTRELA: receita por ano, departamento e estado (3 junções)
SELECT t.ano,
       l.departamento,
       lj.estado,
       SUM(f.quantidade)     AS quantidade,
       SUM(f.valor_liquido)  AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_tempo t  ON t.sk_tempo = f.sk_tempo
JOIN dw.dim_livro l  ON l.sk_livro = f.sk_livro
JOIN dw.dim_loja  lj ON lj.sk_loja = f.sk_loja
GROUP BY t.ano, l.departamento, lj.estado
ORDER BY t.ano, l.departamento, lj.estado;

-- T1-FLOCO: receita por ano, departamento e estado (7 junções)
SELECT t.ano,
       d.nome                AS departamento,
       e.sigla               AS estado,
       SUM(f.quantidade)     AS quantidade,
       SUM(f.valor_liquido)  AS receita_liquida
FROM dw_floco.fato_venda f
JOIN dw_floco.dim_tempo        t  ON t.sk_tempo        = f.sk_tempo
JOIN dw_floco.dim_livro        l  ON l.sk_livro        = f.sk_livro
JOIN dw_floco.dim_categoria    c  ON c.sk_categoria    = l.sk_categoria
JOIN dw_floco.dim_departamento d  ON d.sk_departamento = c.sk_departamento
JOIN dw_floco.dim_loja         lj ON lj.sk_loja        = f.sk_loja
JOIN dw_floco.dim_cidade       ci ON ci.sk_cidade      = lj.sk_cidade
JOIN dw_floco.dim_estado       e  ON e.sk_estado       = ci.sk_estado
GROUP BY t.ano, d.nome, e.sigla
ORDER BY t.ano, d.nome, e.sigla;

-- T2-OLTP: roll-up por ano, trimestre e canal (2 junções)
SELECT EXTRACT(YEAR FROM v.data_hora)::INT     AS ano,
       EXTRACT(QUARTER FROM v.data_hora)::INT  AS trimestre,
       lj.tipo_canal,
       SUM(iv.quantidade * iv.preco_unitario - iv.desconto) AS receita_liquida
FROM public.item_venda iv
JOIN public.venda v  ON v.id  = iv.venda_id
JOIN public.loja  lj ON lj.id = v.loja_id
GROUP BY ROLLUP (1, 2, 3)
ORDER BY 1, 2, 3;

-- T2-ESTRELA: roll-up por ano, trimestre e canal (2 junções)
SELECT t.ano, t.trimestre, lj.tipo_canal,
       SUM(f.valor_liquido) AS receita_liquida
FROM dw.fato_venda f
JOIN dw.dim_tempo t  ON t.sk_tempo = f.sk_tempo
JOIN dw.dim_loja  lj ON lj.sk_loja = f.sk_loja
GROUP BY ROLLUP (t.ano, t.trimestre, lj.tipo_canal)
ORDER BY 1, 2, 3;

-- T2-FLOCO: roll-up por ano, trimestre e canal (2 junções)
SELECT t.ano, t.trimestre, lj.tipo_canal,
       SUM(f.valor_liquido) AS receita_liquida
FROM dw_floco.fato_venda f
JOIN dw_floco.dim_tempo t  ON t.sk_tempo = f.sk_tempo
JOIN dw_floco.dim_loja  lj ON lj.sk_loja = f.sk_loja
GROUP BY ROLLUP (t.ano, t.trimestre, lj.tipo_canal)
ORDER BY 1, 2, 3;
