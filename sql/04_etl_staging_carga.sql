-- ============================================================================
-- 04_etl_staging_carga.sql
-- Área de Staging, Auditoria (etl_log) e Pipeline ETL (OLTP -> dw e dw_floco)
-- ============================================================================

BEGIN;

CREATE SCHEMA IF NOT EXISTS staging;

-- Tabela de log para comprovação de contagens antes e depois
CREATE TABLE IF NOT EXISTS dw.etl_log (
                                          id                BIGSERIAL     PRIMARY KEY,
                                          id_execucao       INTEGER       NOT NULL,
                                          data_execucao     TIMESTAMP     NOT NULL DEFAULT NOW(),
    tabela            VARCHAR(60)   NOT NULL,
    linhas_antes      BIGINT        NOT NULL,
    linhas_depois     BIGINT        NOT NULL,
    linhas_inseridas  BIGINT        NOT NULL
    );

-- Tabelas de Staging (limpas a cada execução)
DROP TABLE IF EXISTS staging.stg_livro, staging.stg_cliente, staging.stg_loja,
    staging.stg_vendedor, staging.stg_venda_item;

CREATE TABLE staging.stg_livro (
                                   id_origem            BIGINT        NOT NULL,
                                   isbn                 VARCHAR(20)   NOT NULL,
                                   titulo               VARCHAR(150)  NOT NULL,
                                   autores              VARCHAR(500)  NOT NULL,
                                   editora              VARCHAR(80)   NOT NULL,
                                   tipo_capa            VARCHAR(10)   NOT NULL,
                                   ano_publicacao       SMALLINT,
                                   categoria_id_origem  BIGINT        NOT NULL,
                                   categoria            VARCHAR(60)   NOT NULL,
                                   departamento         VARCHAR(60)   NOT NULL
);

CREATE TABLE staging.stg_cliente (
                                     id_origem      BIGINT        NOT NULL,
                                     nome           VARCHAR(120)  NOT NULL,
                                     cidade         VARCHAR(80)   NOT NULL,
                                     estado         CHAR(2)       NOT NULL,
                                     regiao         VARCHAR(15)   NOT NULL,
                                     data_cadastro  DATE          NOT NULL
);

CREATE TABLE staging.stg_loja (
                                  id_origem   BIGINT        NOT NULL,
                                  nome        VARCHAR(100)  NOT NULL,
                                  tipo_canal  VARCHAR(10)   NOT NULL,
                                  cidade      VARCHAR(80)   NOT NULL,
                                  estado      CHAR(2)       NOT NULL,
                                  regiao      VARCHAR(15)   NOT NULL
);

CREATE TABLE staging.stg_vendedor (
                                      id_origem  BIGINT        NOT NULL,
                                      nome       VARCHAR(120)  NOT NULL,
                                      matricula  VARCHAR(20)   NOT NULL,
                                      cargo      VARCHAR(50)   NOT NULL
);

CREATE TABLE staging.stg_venda_item (
                                        id_item_origem      BIGINT         NOT NULL,
                                        num_venda           BIGINT         NOT NULL,
                                        sk_tempo            INTEGER        NOT NULL,
                                        livro_id_origem     BIGINT         NOT NULL,
                                        cliente_id_origem   BIGINT         NOT NULL,
                                        loja_id_origem      BIGINT         NOT NULL,
                                        vendedor_id_origem  BIGINT,
                                        forma_pagamento     VARCHAR(20)    NOT NULL,
                                        quantidade          INTEGER        NOT NULL,
                                        valor_bruto         NUMERIC(12,2)  NOT NULL,
                                        desconto            NUMERIC(12,2)  NOT NULL,
                                        valor_liquido       NUMERIC(12,2)  NOT NULL
);

-- Função auxiliar para derivar Região a partir da UF
CREATE OR REPLACE FUNCTION staging.fn_regiao_por_uf(p_uf CHAR(2))
RETURNS VARCHAR(15)
LANGUAGE plpgsql AS $$
BEGIN
CASE UPPER(TRIM(p_uf))
        WHEN 'AC', 'AP', 'AM', 'PA', 'RO', 'RR', 'TO' THEN RETURN 'Norte';
WHEN 'AL', 'BA', 'CE', 'MA', 'PB', 'PE', 'PI', 'RN', 'SE' THEN RETURN 'Nordeste';
WHEN 'DF', 'GO', 'MT', 'MS' THEN RETURN 'Centro-Oeste';
WHEN 'ES', 'MG', 'RJ', 'SP' THEN RETURN 'Sudeste';
WHEN 'PR', 'RS', 'SC' THEN RETURN 'Sul';
ELSE RETURN 'Não informada';
END CASE;
END;
$$;

-- Função principal do ETL (executa Extração, Transformação e Carga em dw e dw_floco)
CREATE OR REPLACE FUNCTION staging.executar_etl()
RETURNS VOID
LANGUAGE plpgsql AS $$
DECLARE
v_data_ini       DATE;
    v_data_fim       DATE;
    v_ultimo_item    BIGINT;
    v_nomes_mes      TEXT[] := ARRAY['Janeiro','Fevereiro','Março','Abril','Maio','Junho',
                                     'Julho','Agosto','Setembro','Outubro','Novembro','Dezembro'];
    v_nomes_dia      TEXT[] := ARRAY['Segunda-feira','Terça-feira','Quarta-feira','Quinta-feira',
                                     'Sexta-feira','Sábado','Domingo'];
BEGIN
    -- ========================================================================
    -- 1. DIMENSÃO TEMPO (dw e dw_floco)
    -- ========================================================================
SELECT COALESCE(MIN(data_hora)::date, CURRENT_DATE - 730),
       GREATEST(COALESCE(MAX(data_hora)::date, CURRENT_DATE), CURRENT_DATE)
INTO v_data_ini, v_data_fim
FROM public.venda;

INSERT INTO dw.dim_tempo (sk_tempo, data, dia, mes, nome_mes, trimestre, semestre, ano, dia_semana, num_dia_semana, fim_de_semana)
SELECT
    TO_CHAR(d, 'YYYYMMDD')::INTEGER,
    d::DATE,
    EXTRACT(DAY FROM d)::SMALLINT,
    EXTRACT(MONTH FROM d)::SMALLINT,
    v_nomes_mes[EXTRACT(MONTH FROM d)::INT],
    EXTRACT(QUARTER FROM d)::SMALLINT,
    CASE WHEN EXTRACT(MONTH FROM d) <= 6 THEN 1 ELSE 2 END,
    EXTRACT(YEAR FROM d)::SMALLINT,
    v_nomes_dia[EXTRACT(ISODOW FROM d)::INT],
    EXTRACT(ISODOW FROM d)::SMALLINT,
    (EXTRACT(ISODOW FROM d) IN (6, 7))
FROM generate_series(v_data_ini, v_data_fim, INTERVAL '1 day') AS d
    ON CONFLICT (sk_tempo) DO NOTHING;

INSERT INTO dw_floco.dim_tempo (sk_tempo, data, dia, mes, nome_mes, trimestre, semestre, ano, dia_semana, num_dia_semana, fim_de_semana)
SELECT sk_tempo, data, dia, mes, nome_mes, trimestre, semestre, ano, dia_semana, num_dia_semana, fim_de_semana
FROM dw.dim_tempo
    ON CONFLICT (sk_tempo) DO NOTHING;

-- ========================================================================
-- 2. EXTRAÇÃO E TRANSFORMAÇÃO PARA STAGING (limpeza, nulos, padronização)
-- ========================================================================
TRUNCATE staging.stg_livro, staging.stg_cliente, staging.stg_loja,
             staging.stg_vendedor, staging.stg_venda_item;

INSERT INTO staging.stg_livro
SELECT
    l.id,
    TRIM(l.isbn),
    TRIM(l.titulo),
    COALESCE(STRING_AGG(DISTINCT TRIM(a.nome), '; ' ORDER BY TRIM(a.nome)), 'Autor não informado'),
    COALESCE(NULLIF(TRIM(l.editora), ''), 'Não informada'),
    COALESCE(NULLIF(TRIM(dl.tipo_capa), ''), 'BROCHURA'),
    dl.ano_publicacao::SMALLINT,
    c.id,
    TRIM(c.nome),
    TRIM(c.departamento)
FROM public.livro l
         JOIN public.categoria c ON c.id = l.categoria_id
         LEFT JOIN public.detalhe_livro dl ON dl.livro_id = l.id
         LEFT JOIN public.livro_autor la ON la.livro_id = l.id
         LEFT JOIN public.autor a ON a.id = la.autor_id
GROUP BY l.id, l.isbn, l.titulo, l.editora, dl.tipo_capa, dl.ano_publicacao, c.id, c.nome, c.departamento;

INSERT INTO staging.stg_cliente
SELECT
    cl.pessoa_id,
    INITCAP(TRIM(p.nome)),
    INITCAP(TRIM(p.cidade)),
    UPPER(TRIM(p.estado))::CHAR(2),
    staging.fn_regiao_por_uf(UPPER(TRIM(p.estado))::CHAR(2)),
    cl.data_cadastro
FROM public.cliente cl
         JOIN public.pessoa p ON p.id = cl.pessoa_id;

INSERT INTO staging.stg_loja
SELECT
    lj.id,
    TRIM(lj.nome),
    UPPER(TRIM(lj.tipo_canal)),
    INITCAP(TRIM(lj.cidade)),
    UPPER(TRIM(lj.estado))::CHAR(2),
    staging.fn_regiao_por_uf(UPPER(TRIM(lj.estado))::CHAR(2))
FROM public.loja lj;

INSERT INTO staging.stg_vendedor
SELECT
    f.pessoa_id,
    INITCAP(TRIM(p.nome)),
    UPPER(TRIM(f.matricula)),
    INITCAP(TRIM(f.cargo))
FROM public.funcionario f
         JOIN public.pessoa p ON p.id = f.pessoa_id;

-- Carga incremental: só extrai itens ainda não carregados no DW
SELECT COALESCE(MAX(id_item_origem), 0) INTO v_ultimo_item FROM dw.fato_venda;

INSERT INTO staging.stg_venda_item
SELECT
    iv.id,
    v.id,
    TO_CHAR(v.data_hora, 'YYYYMMDD')::INTEGER,
    iv.livro_id,
    v.cliente_id,
    v.loja_id,
    v.funcionario_id,
    UPPER(TRIM(v.forma_pagamento)),
    iv.quantidade,
    ROUND((iv.quantidade * iv.preco_unitario)::NUMERIC, 2),
    ROUND(COALESCE(iv.desconto, 0)::NUMERIC, 2),
    ROUND(((iv.quantidade * iv.preco_unitario) - COALESCE(iv.desconto, 0))::NUMERIC, 2)
FROM public.item_venda iv
         JOIN public.venda v ON v.id = iv.venda_id
WHERE iv.id > v_ultimo_item;

-- ========================================================================
-- 3. CARGA NO MODELO ESTRELA (schema dw)
-- ========================================================================
-- SCD Tipo 1: dim_livro, dim_loja, dim_vendedor
INSERT INTO dw.dim_livro (id_origem, isbn, titulo, autores, editora, tipo_capa, ano_publicacao, categoria, departamento)
SELECT id_origem, isbn, titulo, autores, editora, tipo_capa, ano_publicacao, categoria, departamento
FROM staging.stg_livro
    ON CONFLICT (id_origem) DO UPDATE SET
    isbn = EXCLUDED.isbn, titulo = EXCLUDED.titulo, autores = EXCLUDED.autores,
                                   editora = EXCLUDED.editora, tipo_capa = EXCLUDED.tipo_capa,
                                   ano_publicacao = EXCLUDED.ano_publicacao, categoria = EXCLUDED.categoria,
                                   departamento = EXCLUDED.departamento;

INSERT INTO dw.dim_loja (id_origem, nome, tipo_canal, cidade, estado, regiao)
SELECT id_origem, nome, tipo_canal, cidade, estado, regiao
FROM staging.stg_loja
    ON CONFLICT (id_origem) DO UPDATE SET
    nome = EXCLUDED.nome, tipo_canal = EXCLUDED.tipo_canal,
                                   cidade = EXCLUDED.cidade, estado = EXCLUDED.estado, regiao = EXCLUDED.regiao;

INSERT INTO dw.dim_vendedor (id_origem, nome, matricula, cargo)
SELECT id_origem, nome, matricula, cargo
FROM staging.stg_vendedor
    ON CONFLICT (id_origem) DO UPDATE SET
    nome = EXCLUDED.nome, matricula = EXCLUDED.matricula, cargo = EXCLUDED.cargo;

-- SCD Tipo 2 na dw.dim_cliente (fecha versão antiga se mudou cidade/estado/nome)
UPDATE dw.dim_cliente d
SET data_fim = CURRENT_DATE,
    atual    = FALSE
    FROM staging.stg_cliente s
WHERE d.id_origem = s.id_origem
  AND d.atual = TRUE
  AND (d.cidade <> s.cidade OR d.estado <> s.estado OR d.nome <> s.nome);

INSERT INTO dw.dim_cliente (id_origem, nome, cidade, estado, regiao, data_cadastro, data_inicio, data_fim, atual)
SELECT s.id_origem, s.nome, s.cidade, s.estado, s.regiao, s.data_cadastro, CURRENT_DATE, DATE '9999-12-31', TRUE
FROM staging.stg_cliente s
WHERE NOT EXISTS (
    SELECT 1 FROM dw.dim_cliente d
    WHERE d.id_origem = s.id_origem AND d.atual = TRUE
);

-- Fato Venda (Estrela)
INSERT INTO dw.fato_venda (
    sk_tempo, sk_livro, sk_cliente, sk_loja, sk_vendedor, sk_pagamento,
    num_venda, id_item_origem, quantidade, valor_bruto, desconto, valor_liquido
)
SELECT
    s.sk_tempo,
    dl.sk_livro,
    dc.sk_cliente,
    dlj.sk_loja,
    COALESCE(dv.sk_vendedor, 0),
    dp.sk_pagamento,
    s.num_venda,
    s.id_item_origem,
    s.quantidade,
    s.valor_bruto,
    s.desconto,
    s.valor_liquido
FROM staging.stg_venda_item s
         JOIN dw.dim_livro dl ON dl.id_origem = s.livro_id_origem
         JOIN dw.dim_cliente dc ON dc.id_origem = s.cliente_id_origem AND dc.atual = TRUE
         JOIN dw.dim_loja dlj ON dlj.id_origem = s.loja_id_origem
         LEFT JOIN dw.dim_vendedor dv ON dv.id_origem = s.vendedor_id_origem
         JOIN dw.dim_pagamento dp ON dp.forma_pagamento = s.forma_pagamento;

-- ========================================================================
-- 4. CARGA NO MODELO FLOCO DE NEVE (schema dw_floco)
-- ========================================================================
INSERT INTO dw_floco.dim_departamento (nome)
SELECT DISTINCT departamento FROM staging.stg_livro
    ON CONFLICT (nome) DO NOTHING;

INSERT INTO dw_floco.dim_categoria (id_origem, nome, sk_departamento)
SELECT DISTINCT s.categoria_id_origem, s.categoria, dd.sk_departamento
FROM staging.stg_livro s
         JOIN dw_floco.dim_departamento dd ON dd.nome = s.departamento
    ON CONFLICT (id_origem) DO UPDATE SET
    nome = EXCLUDED.nome, sk_departamento = EXCLUDED.sk_departamento;

INSERT INTO dw_floco.dim_livro (id_origem, isbn, titulo, autores, editora, tipo_capa, ano_publicacao, sk_categoria)
SELECT s.id_origem, s.isbn, s.titulo, s.autores, s.editora, s.tipo_capa, s.ano_publicacao, dc.sk_categoria
FROM staging.stg_livro s
         JOIN dw_floco.dim_categoria dc ON dc.id_origem = s.categoria_id_origem
    ON CONFLICT (id_origem) DO UPDATE SET
    isbn = EXCLUDED.isbn, titulo = EXCLUDED.titulo, autores = EXCLUDED.autores,
                                   editora = EXCLUDED.editora, tipo_capa = EXCLUDED.tipo_capa,
                                   ano_publicacao = EXCLUDED.ano_publicacao, sk_categoria = EXCLUDED.sk_categoria;

INSERT INTO dw_floco.dim_estado (sigla, regiao)
SELECT DISTINCT estado, regiao FROM staging.stg_cliente
UNION
SELECT DISTINCT estado, regiao FROM staging.stg_loja
    ON CONFLICT (sigla) DO NOTHING;

INSERT INTO dw_floco.dim_cidade (nome, sk_estado)
SELECT DISTINCT x.cidade, de.sk_estado
FROM (
         SELECT cidade, estado FROM staging.stg_cliente
         UNION
         SELECT cidade, estado FROM staging.stg_loja
     ) x
         JOIN dw_floco.dim_estado de ON de.sigla = x.estado
    ON CONFLICT (nome, sk_estado) DO NOTHING;

INSERT INTO dw_floco.dim_loja (id_origem, nome, tipo_canal, sk_cidade)
SELECT s.id_origem, s.nome, s.tipo_canal, dcid.sk_cidade
FROM staging.stg_loja s
         JOIN dw_floco.dim_estado de ON de.sigla = s.estado
         JOIN dw_floco.dim_cidade dcid ON dcid.nome = s.cidade AND dcid.sk_estado = de.sk_estado
    ON CONFLICT (id_origem) DO UPDATE SET
    nome = EXCLUDED.nome, tipo_canal = EXCLUDED.tipo_canal, sk_cidade = EXCLUDED.sk_cidade;

INSERT INTO dw_floco.dim_vendedor (id_origem, nome, matricula, cargo)
SELECT id_origem, nome, matricula, cargo FROM staging.stg_vendedor
    ON CONFLICT (id_origem) DO UPDATE SET
    nome = EXCLUDED.nome, matricula = EXCLUDED.matricula, cargo = EXCLUDED.cargo;

-- SCD Tipo 2 na dw_floco.dim_cliente
UPDATE dw_floco.dim_cliente d
SET data_fim = CURRENT_DATE,
    atual    = FALSE
    FROM staging.stg_cliente s
      JOIN dw_floco.dim_estado de ON de.sigla = s.estado
    JOIN dw_floco.dim_cidade dcid ON dcid.nome = s.cidade AND dcid.sk_estado = de.sk_estado
WHERE d.id_origem = s.id_origem
  AND d.atual = TRUE
  AND (d.sk_cidade <> dcid.sk_cidade OR d.nome <> s.nome);

INSERT INTO dw_floco.dim_cliente (id_origem, nome, data_cadastro, sk_cidade, data_inicio, data_fim, atual)
SELECT s.id_origem, s.nome, s.data_cadastro, dcid.sk_cidade, CURRENT_DATE, DATE '9999-12-31', TRUE
FROM staging.stg_cliente s
         JOIN dw_floco.dim_estado de ON de.sigla = s.estado
         JOIN dw_floco.dim_cidade dcid ON dcid.nome = s.cidade AND dcid.sk_estado = de.sk_estado
WHERE NOT EXISTS (
    SELECT 1 FROM dw_floco.dim_cliente d
    WHERE d.id_origem = s.id_origem AND d.atual = TRUE
);

-- Fato Venda (Floco de Neve)
INSERT INTO dw_floco.fato_venda (
    sk_tempo, sk_livro, sk_cliente, sk_loja, sk_vendedor, sk_pagamento,
    num_venda, id_item_origem, quantidade, valor_bruto, desconto, valor_liquido
)
SELECT
    s.sk_tempo,
    dl.sk_livro,
    dc.sk_cliente,
    dlj.sk_loja,
    COALESCE(dv.sk_vendedor, 0),
    dp.sk_pagamento,
    s.num_venda,
    s.id_item_origem,
    s.quantidade,
    s.valor_bruto,
    s.desconto,
    s.valor_liquido
FROM staging.stg_venda_item s
         JOIN dw_floco.dim_livro dl ON dl.id_origem = s.livro_id_origem
         JOIN dw_floco.dim_cliente dc ON dc.id_origem = s.cliente_id_origem AND dc.atual = TRUE
         JOIN dw_floco.dim_loja dlj ON dlj.id_origem = s.loja_id_origem
         LEFT JOIN dw_floco.dim_vendedor dv ON dv.id_origem = s.vendedor_id_origem
         JOIN dw_floco.dim_pagamento dp ON dp.forma_pagamento = s.forma_pagamento
    ON CONFLICT (id_item_origem) DO NOTHING;
END;
$$;

COMMIT;