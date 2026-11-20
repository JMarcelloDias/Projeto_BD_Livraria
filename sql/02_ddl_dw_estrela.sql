-- Livraria - DDL do DW, modelo ESTRELA (PostgreSQL, esquema dw)
--
-- Assunto: venda de livros.
-- Grão da fato: um livro vendido em uma venda, ou seja, uma linha de
-- item_venda do OLTP (a combinação venda + livro é única no OLTP).
--
-- Dimensões (todas desnormalizadas, ligadas direto à fato):
--   dim_tempo, dim_livro, dim_cliente (SCD tipo 2), dim_loja,
--   dim_vendedor, dim_pagamento
-- Medidas: quantidade, valor_bruto, desconto, valor_liquido

BEGIN;

-- DROP SCHEMA IF EXISTS dw CASCADE;
CREATE SCHEMA IF NOT EXISTS dw;

-- Tempo: chave inteligente AAAAMMDD, gerada pelo ETL (não vem do OLTP)

CREATE TABLE dw.dim_tempo (
    sk_tempo        INTEGER      NOT NULL,          -- ex.: 20261019
    data            DATE         NOT NULL,
    dia             SMALLINT     NOT NULL,
    mes             SMALLINT     NOT NULL,
    nome_mes        VARCHAR(15)  NOT NULL,          -- 'Janeiro' ... 'Dezembro'
    trimestre       SMALLINT     NOT NULL,
    semestre        SMALLINT     NOT NULL,
    ano             SMALLINT     NOT NULL,
    dia_semana      VARCHAR(15)  NOT NULL,          -- 'Segunda-feira' ... 'Domingo'
    num_dia_semana  SMALLINT     NOT NULL,          -- ISO: 1 = segunda ... 7 = domingo
    fim_de_semana   BOOLEAN      NOT NULL,
    CONSTRAINT pk_dim_tempo           PRIMARY KEY (sk_tempo),
    CONSTRAINT uq_dim_tempo_data      UNIQUE (data),
    CONSTRAINT ck_dim_tempo_mes       CHECK (mes BETWEEN 1 AND 12),
    CONSTRAINT ck_dim_tempo_trimestre CHECK (trimestre BETWEEN 1 AND 4),
    CONSTRAINT ck_dim_tempo_semestre  CHECK (semestre IN (1, 2)),
    CONSTRAINT ck_dim_tempo_dia_sem   CHECK (num_dia_semana BETWEEN 1 AND 7)
);

-- Livro: hierarquia Livro > Categoria > Departamento achatada na mesma linha.
-- SCD tipo 1 (correções sobrescrevem). Autores (N:N no OLTP) viram texto.

CREATE TABLE dw.dim_livro (
    sk_livro        SERIAL        NOT NULL,
    id_origem       BIGINT        NOT NULL,         -- livro.id do OLTP
    isbn            VARCHAR(20)   NOT NULL,
    titulo          VARCHAR(150)  NOT NULL,
    autores         VARCHAR(500)  NOT NULL,         -- 'Autor A; Autor B'
    editora         VARCHAR(80)   NOT NULL,         -- 'Não informada' quando nula
    tipo_capa       VARCHAR(10)   NOT NULL,
    ano_publicacao  SMALLINT,
    categoria       VARCHAR(60)   NOT NULL,
    departamento    VARCHAR(60)   NOT NULL,
    CONSTRAINT pk_dim_livro           PRIMARY KEY (sk_livro),
    CONSTRAINT uq_dim_livro_id_origem UNIQUE (id_origem)
);

-- Cliente: SCD tipo 2 (mudança de cidade/estado gera nova versão).
-- data_fim = 9999-12-31 na versão vigente, para não haver nulo.

CREATE TABLE dw.dim_cliente (
    sk_cliente     SERIAL        NOT NULL,
    id_origem      BIGINT        NOT NULL,          -- cliente.pessoa_id do OLTP
    nome           VARCHAR(120)  NOT NULL,
    cidade         VARCHAR(80)   NOT NULL,
    estado         CHAR(2)       NOT NULL,
    regiao         VARCHAR(15)   NOT NULL,          -- derivada do estado no ETL
    data_cadastro  DATE          NOT NULL,
    data_inicio    DATE          NOT NULL,
    data_fim       DATE          NOT NULL DEFAULT DATE '9999-12-31',
    atual          BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_dim_cliente           PRIMARY KEY (sk_cliente),
    CONSTRAINT ck_dim_cliente_vigencia  CHECK (data_fim >= data_inicio)
);

-- No máximo uma versão vigente por cliente do OLTP
CREATE UNIQUE INDEX uq_dim_cliente_atual ON dw.dim_cliente (id_origem) WHERE atual;

-- Loja: hierarquia Loja > Cidade > Estado > Região achatada.

CREATE TABLE dw.dim_loja (
    sk_loja     SERIAL        NOT NULL,
    id_origem   BIGINT        NOT NULL,             -- loja.id do OLTP
    nome        VARCHAR(100)  NOT NULL,
    tipo_canal  VARCHAR(10)   NOT NULL,             -- FISICA | ONLINE
    cidade      VARCHAR(80)   NOT NULL,
    estado      CHAR(2)       NOT NULL,
    regiao      VARCHAR(15)   NOT NULL,
    CONSTRAINT pk_dim_loja            PRIMARY KEY (sk_loja),
    CONSTRAINT uq_dim_loja_id_origem  UNIQUE (id_origem),
    CONSTRAINT ck_dim_loja_tipo_canal CHECK (tipo_canal IN ('FISICA', 'ONLINE'))
);

-- Vendedor: venda online não tem funcionário (venda.funcionario_id nulo).
-- Em vez de FK nula na fato, a linha sk_vendedor = 0 representa "Não se aplica".

CREATE TABLE dw.dim_vendedor (
    sk_vendedor  SERIAL        NOT NULL,
    id_origem    BIGINT,                            -- funcionario.pessoa_id; nulo só na linha 0
    nome         VARCHAR(120)  NOT NULL,
    matricula    VARCHAR(20)   NOT NULL,
    cargo        VARCHAR(50)   NOT NULL,
    CONSTRAINT pk_dim_vendedor           PRIMARY KEY (sk_vendedor),
    CONSTRAINT uq_dim_vendedor_id_origem UNIQUE (id_origem)
);

INSERT INTO dw.dim_vendedor (sk_vendedor, id_origem, nome, matricula, cargo)
VALUES (0, NULL, 'Não se aplica', '-', 'Não se aplica');

-- Pagamento: domínio fixo (enum FormaPagamento do OLTP).

CREATE TABLE dw.dim_pagamento (
    sk_pagamento     SMALLINT     NOT NULL,
    forma_pagamento  VARCHAR(20)  NOT NULL,         -- valor do enum no OLTP
    descricao        VARCHAR(30)  NOT NULL,
    CONSTRAINT pk_dim_pagamento       PRIMARY KEY (sk_pagamento),
    CONSTRAINT uq_dim_pagamento_forma UNIQUE (forma_pagamento)
);

INSERT INTO dw.dim_pagamento (sk_pagamento, forma_pagamento, descricao) VALUES
    (1, 'PIX',            'Pix'),
    (2, 'CARTAO_CREDITO', 'Cartão de crédito'),
    (3, 'BOLETO',         'Boleto'),
    (4, 'DINHEIRO',       'Dinheiro');

-- Fato

CREATE TABLE dw.fato_venda (
    sk_fato          BIGSERIAL      NOT NULL,
    sk_tempo         INTEGER        NOT NULL,
    sk_livro         INTEGER        NOT NULL,
    sk_cliente       INTEGER        NOT NULL,
    sk_loja          INTEGER        NOT NULL,
    sk_vendedor      INTEGER        NOT NULL DEFAULT 0,
    sk_pagamento     SMALLINT       NOT NULL,
    num_venda        BIGINT         NOT NULL,       -- dimensão degenerada (venda.id)
    id_item_origem   BIGINT         NOT NULL,       -- item_venda.id, controle da carga incremental
    quantidade       INTEGER        NOT NULL,
    valor_bruto      NUMERIC(12,2)  NOT NULL,       -- quantidade * preco_unitario
    desconto         NUMERIC(12,2)  NOT NULL,
    valor_liquido    NUMERIC(12,2)  NOT NULL,       -- valor_bruto - desconto
    CONSTRAINT pk_fato_venda              PRIMARY KEY (sk_fato),
    CONSTRAINT uq_fato_venda_item_origem  UNIQUE (id_item_origem),
    CONSTRAINT ck_fato_venda_quantidade   CHECK (quantidade > 0),
    CONSTRAINT ck_fato_venda_liquido      CHECK (valor_liquido = valor_bruto - desconto),
    CONSTRAINT fk_fato_venda_tempo        FOREIGN KEY (sk_tempo)     REFERENCES dw.dim_tempo (sk_tempo),
    CONSTRAINT fk_fato_venda_livro        FOREIGN KEY (sk_livro)     REFERENCES dw.dim_livro (sk_livro),
    CONSTRAINT fk_fato_venda_cliente      FOREIGN KEY (sk_cliente)   REFERENCES dw.dim_cliente (sk_cliente),
    CONSTRAINT fk_fato_venda_loja         FOREIGN KEY (sk_loja)      REFERENCES dw.dim_loja (sk_loja),
    CONSTRAINT fk_fato_venda_vendedor     FOREIGN KEY (sk_vendedor)  REFERENCES dw.dim_vendedor (sk_vendedor),
    CONSTRAINT fk_fato_venda_pagamento    FOREIGN KEY (sk_pagamento) REFERENCES dw.dim_pagamento (sk_pagamento)
);

CREATE INDEX ix_fato_venda_tempo     ON dw.fato_venda (sk_tempo);
CREATE INDEX ix_fato_venda_livro     ON dw.fato_venda (sk_livro);
CREATE INDEX ix_fato_venda_cliente   ON dw.fato_venda (sk_cliente);
CREATE INDEX ix_fato_venda_loja      ON dw.fato_venda (sk_loja);
CREATE INDEX ix_fato_venda_vendedor  ON dw.fato_venda (sk_vendedor);
CREATE INDEX ix_fato_venda_pagamento ON dw.fato_venda (sk_pagamento);

COMMIT;
