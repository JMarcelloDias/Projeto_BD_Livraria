-- Livraria - DDL do DW, modelo FLOCO DE NEVE (PostgreSQL, esquema dw_floco)
--
-- Mesmo assunto, mesmo grão e mesmas medidas do modelo estrela (02_ddl_dw_estrela.sql):
-- uma linha da fato = um livro vendido em uma venda (linha de item_venda do OLTP).
--
-- Diferença: duas hierarquias saem da dimensão e viram tabelas próprias.
--   Produto:   dim_livro -> dim_categoria -> dim_departamento
--   Geografia: dim_loja / dim_cliente -> dim_cidade -> dim_estado
-- dim_tempo, dim_vendedor e dim_pagamento continuam iguais às da estrela.

BEGIN;

-- DROP SCHEMA IF EXISTS dw_floco CASCADE;
CREATE SCHEMA IF NOT EXISTS dw_floco;

-- Tempo (igual à estrela)

CREATE TABLE dw_floco.dim_tempo (
    sk_tempo        INTEGER      NOT NULL,          -- ex.: 20261019
    data            DATE         NOT NULL,
    dia             SMALLINT     NOT NULL,
    mes             SMALLINT     NOT NULL,
    nome_mes        VARCHAR(15)  NOT NULL,
    trimestre       SMALLINT     NOT NULL,
    semestre        SMALLINT     NOT NULL,
    ano             SMALLINT     NOT NULL,
    dia_semana      VARCHAR(15)  NOT NULL,
    num_dia_semana  SMALLINT     NOT NULL,          -- ISO: 1 = segunda ... 7 = domingo
    fim_de_semana   BOOLEAN      NOT NULL,
    CONSTRAINT pk_dim_tempo           PRIMARY KEY (sk_tempo),
    CONSTRAINT uq_dim_tempo_data      UNIQUE (data),
    CONSTRAINT ck_dim_tempo_mes       CHECK (mes BETWEEN 1 AND 12),
    CONSTRAINT ck_dim_tempo_trimestre CHECK (trimestre BETWEEN 1 AND 4),
    CONSTRAINT ck_dim_tempo_semestre  CHECK (semestre IN (1, 2)),
    CONSTRAINT ck_dim_tempo_dia_sem   CHECK (num_dia_semana BETWEEN 1 AND 7)
);

-- Hierarquia de produto: Departamento > Categoria > Livro

CREATE TABLE dw_floco.dim_departamento (
    sk_departamento  SERIAL       NOT NULL,
    nome             VARCHAR(60)  NOT NULL,
    CONSTRAINT pk_dim_departamento      PRIMARY KEY (sk_departamento),
    CONSTRAINT uq_dim_departamento_nome UNIQUE (nome)
);

CREATE TABLE dw_floco.dim_categoria (
    sk_categoria     SERIAL       NOT NULL,
    id_origem        BIGINT       NOT NULL,         -- categoria.id do OLTP
    nome             VARCHAR(60)  NOT NULL,
    sk_departamento  INTEGER      NOT NULL,
    CONSTRAINT pk_dim_categoria              PRIMARY KEY (sk_categoria),
    CONSTRAINT uq_dim_categoria_id_origem    UNIQUE (id_origem),
    CONSTRAINT fk_dim_categoria_departamento FOREIGN KEY (sk_departamento)
        REFERENCES dw_floco.dim_departamento (sk_departamento)
);

CREATE TABLE dw_floco.dim_livro (
    sk_livro        SERIAL        NOT NULL,
    id_origem       BIGINT        NOT NULL,         -- livro.id do OLTP
    isbn            VARCHAR(20)   NOT NULL,
    titulo          VARCHAR(150)  NOT NULL,
    autores         VARCHAR(500)  NOT NULL,
    editora         VARCHAR(80)   NOT NULL,
    tipo_capa       VARCHAR(10)   NOT NULL,
    ano_publicacao  SMALLINT,
    sk_categoria    INTEGER       NOT NULL,
    CONSTRAINT pk_dim_livro           PRIMARY KEY (sk_livro),
    CONSTRAINT uq_dim_livro_id_origem UNIQUE (id_origem),
    CONSTRAINT fk_dim_livro_categoria FOREIGN KEY (sk_categoria)
        REFERENCES dw_floco.dim_categoria (sk_categoria)
);

-- Hierarquia geográfica: Estado (com região) > Cidade, compartilhada por loja e cliente

CREATE TABLE dw_floco.dim_estado (
    sk_estado  SERIAL       NOT NULL,
    sigla      CHAR(2)      NOT NULL,
    regiao     VARCHAR(15)  NOT NULL,               -- Norte, Nordeste, Centro-Oeste, Sudeste, Sul
    CONSTRAINT pk_dim_estado       PRIMARY KEY (sk_estado),
    CONSTRAINT uq_dim_estado_sigla UNIQUE (sigla)
);

CREATE TABLE dw_floco.dim_cidade (
    sk_cidade  SERIAL       NOT NULL,
    nome       VARCHAR(80)  NOT NULL,
    sk_estado  INTEGER      NOT NULL,
    CONSTRAINT pk_dim_cidade        PRIMARY KEY (sk_cidade),
    CONSTRAINT uq_dim_cidade_estado UNIQUE (nome, sk_estado),
    CONSTRAINT fk_dim_cidade_estado FOREIGN KEY (sk_estado)
        REFERENCES dw_floco.dim_estado (sk_estado)
);

CREATE TABLE dw_floco.dim_loja (
    sk_loja     SERIAL        NOT NULL,
    id_origem   BIGINT        NOT NULL,
    nome        VARCHAR(100)  NOT NULL,
    tipo_canal  VARCHAR(10)   NOT NULL,
    sk_cidade   INTEGER       NOT NULL,
    CONSTRAINT pk_dim_loja            PRIMARY KEY (sk_loja),
    CONSTRAINT uq_dim_loja_id_origem  UNIQUE (id_origem),
    CONSTRAINT ck_dim_loja_tipo_canal CHECK (tipo_canal IN ('FISICA', 'ONLINE')),
    CONSTRAINT fk_dim_loja_cidade     FOREIGN KEY (sk_cidade)
        REFERENCES dw_floco.dim_cidade (sk_cidade)
);

-- Cliente: SCD tipo 2; a mudança de cidade troca sk_cidade numa nova versão

CREATE TABLE dw_floco.dim_cliente (
    sk_cliente     SERIAL        NOT NULL,
    id_origem      BIGINT        NOT NULL,
    nome           VARCHAR(120)  NOT NULL,
    data_cadastro  DATE          NOT NULL,
    sk_cidade      INTEGER       NOT NULL,
    data_inicio    DATE          NOT NULL,
    data_fim       DATE          NOT NULL DEFAULT DATE '9999-12-31',
    atual          BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_dim_cliente          PRIMARY KEY (sk_cliente),
    CONSTRAINT ck_dim_cliente_vigencia CHECK (data_fim >= data_inicio),
    CONSTRAINT fk_dim_cliente_cidade   FOREIGN KEY (sk_cidade)
        REFERENCES dw_floco.dim_cidade (sk_cidade)
);

CREATE UNIQUE INDEX uq_dim_cliente_atual ON dw_floco.dim_cliente (id_origem) WHERE atual;

-- Vendedor e pagamento (iguais à estrela)

CREATE TABLE dw_floco.dim_vendedor (
    sk_vendedor  SERIAL        NOT NULL,
    id_origem    BIGINT,
    nome         VARCHAR(120)  NOT NULL,
    matricula    VARCHAR(20)   NOT NULL,
    cargo        VARCHAR(50)   NOT NULL,
    CONSTRAINT pk_dim_vendedor           PRIMARY KEY (sk_vendedor),
    CONSTRAINT uq_dim_vendedor_id_origem UNIQUE (id_origem)
);

INSERT INTO dw_floco.dim_vendedor (sk_vendedor, id_origem, nome, matricula, cargo)
VALUES (0, NULL, 'Não se aplica', '-', 'Não se aplica');

CREATE TABLE dw_floco.dim_pagamento (
    sk_pagamento     SMALLINT     NOT NULL,
    forma_pagamento  VARCHAR(20)  NOT NULL,
    descricao        VARCHAR(30)  NOT NULL,
    CONSTRAINT pk_dim_pagamento       PRIMARY KEY (sk_pagamento),
    CONSTRAINT uq_dim_pagamento_forma UNIQUE (forma_pagamento)
);

INSERT INTO dw_floco.dim_pagamento (sk_pagamento, forma_pagamento, descricao) VALUES
    (1, 'PIX',            'Pix'),
    (2, 'CARTAO_CREDITO', 'Cartão de crédito'),
    (3, 'BOLETO',         'Boleto'),
    (4, 'DINHEIRO',       'Dinheiro');

-- Fato (mesmas colunas da estrela)

CREATE TABLE dw_floco.fato_venda (
    sk_fato          BIGSERIAL      NOT NULL,
    sk_tempo         INTEGER        NOT NULL,
    sk_livro         INTEGER        NOT NULL,
    sk_cliente       INTEGER        NOT NULL,
    sk_loja          INTEGER        NOT NULL,
    sk_vendedor      INTEGER        NOT NULL DEFAULT 0,
    sk_pagamento     SMALLINT       NOT NULL,
    num_venda        BIGINT         NOT NULL,
    id_item_origem   BIGINT         NOT NULL,
    quantidade       INTEGER        NOT NULL,
    valor_bruto      NUMERIC(12,2)  NOT NULL,
    desconto         NUMERIC(12,2)  NOT NULL,
    valor_liquido    NUMERIC(12,2)  NOT NULL,
    CONSTRAINT pk_fato_venda              PRIMARY KEY (sk_fato),
    CONSTRAINT uq_fato_venda_item_origem  UNIQUE (id_item_origem),
    CONSTRAINT ck_fato_venda_quantidade   CHECK (quantidade > 0),
    CONSTRAINT ck_fato_venda_liquido      CHECK (valor_liquido = valor_bruto - desconto),
    CONSTRAINT fk_fato_venda_tempo        FOREIGN KEY (sk_tempo)     REFERENCES dw_floco.dim_tempo (sk_tempo),
    CONSTRAINT fk_fato_venda_livro        FOREIGN KEY (sk_livro)     REFERENCES dw_floco.dim_livro (sk_livro),
    CONSTRAINT fk_fato_venda_cliente      FOREIGN KEY (sk_cliente)   REFERENCES dw_floco.dim_cliente (sk_cliente),
    CONSTRAINT fk_fato_venda_loja         FOREIGN KEY (sk_loja)      REFERENCES dw_floco.dim_loja (sk_loja),
    CONSTRAINT fk_fato_venda_vendedor     FOREIGN KEY (sk_vendedor)  REFERENCES dw_floco.dim_vendedor (sk_vendedor),
    CONSTRAINT fk_fato_venda_pagamento    FOREIGN KEY (sk_pagamento) REFERENCES dw_floco.dim_pagamento (sk_pagamento)
);

CREATE INDEX ix_fato_venda_tempo        ON dw_floco.fato_venda (sk_tempo);
CREATE INDEX ix_fato_venda_livro        ON dw_floco.fato_venda (sk_livro);
CREATE INDEX ix_fato_venda_cliente      ON dw_floco.fato_venda (sk_cliente);
CREATE INDEX ix_fato_venda_loja         ON dw_floco.fato_venda (sk_loja);
CREATE INDEX ix_fato_venda_vendedor     ON dw_floco.fato_venda (sk_vendedor);
CREATE INDEX ix_fato_venda_pagamento    ON dw_floco.fato_venda (sk_pagamento);
CREATE INDEX ix_dim_livro_categoria     ON dw_floco.dim_livro (sk_categoria);
CREATE INDEX ix_dim_categoria_depto     ON dw_floco.dim_categoria (sk_departamento);
CREATE INDEX ix_dim_cidade_estado       ON dw_floco.dim_cidade (sk_estado);
CREATE INDEX ix_dim_loja_cidade         ON dw_floco.dim_loja (sk_cidade);
CREATE INDEX ix_dim_cliente_cidade      ON dw_floco.dim_cliente (sk_cidade);

COMMIT;
