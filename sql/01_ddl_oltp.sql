-- Livraria - DDL do OLTP (PostgreSQL, banco livraria_oltp)

BEGIN;

-- DROP TABLE IF EXISTS item_venda, venda, livro_autor, autor, detalhe_livro,
--                      livro, categoria, funcionario, cliente, loja, pessoa CASCADE;

-- Pessoas

CREATE TABLE pessoa (
    id          BIGSERIAL       NOT NULL,
    nome        VARCHAR(120)    NOT NULL,
    cpf         VARCHAR(14)     NOT NULL,
    email       VARCHAR(100),
    logradouro  VARCHAR(150),
    cidade      VARCHAR(80)     NOT NULL,
    estado      VARCHAR(2)      NOT NULL,
    cep         VARCHAR(10),
    CONSTRAINT pk_pessoa     PRIMARY KEY (id),
    CONSTRAINT uq_pessoa_cpf UNIQUE (cpf)
);

CREATE TABLE loja (
    id          BIGSERIAL       NOT NULL,
    nome        VARCHAR(100)    NOT NULL,
    tipo_canal  VARCHAR(10)     NOT NULL,
    logradouro  VARCHAR(150),
    cidade      VARCHAR(80)     NOT NULL,
    estado      VARCHAR(2)      NOT NULL,
    cep         VARCHAR(10),
    CONSTRAINT pk_loja            PRIMARY KEY (id),
    CONSTRAINT ck_loja_tipo_canal CHECK (tipo_canal IN ('FISICA', 'ONLINE'))
);

CREATE TABLE cliente (
    pessoa_id      BIGINT  NOT NULL,
    data_cadastro  DATE    NOT NULL,
    CONSTRAINT pk_cliente        PRIMARY KEY (pessoa_id),
    CONSTRAINT fk_cliente_pessoa FOREIGN KEY (pessoa_id) REFERENCES pessoa (id)
);

CREATE TABLE funcionario (
    pessoa_id  BIGINT       NOT NULL,
    matricula  VARCHAR(20)  NOT NULL,
    cargo      VARCHAR(50)  NOT NULL,
    loja_id    BIGINT       NOT NULL,
    CONSTRAINT pk_funcionario           PRIMARY KEY (pessoa_id),
    CONSTRAINT uq_funcionario_matricula UNIQUE (matricula),
    CONSTRAINT fk_funcionario_pessoa    FOREIGN KEY (pessoa_id) REFERENCES pessoa (id),
    CONSTRAINT fk_funcionario_loja      FOREIGN KEY (loja_id)   REFERENCES loja (id)
);

-- Livros

CREATE TABLE categoria (
    id            BIGSERIAL    NOT NULL,
    nome          VARCHAR(60)  NOT NULL,
    departamento  VARCHAR(60)  NOT NULL,
    CONSTRAINT pk_categoria      PRIMARY KEY (id),
    CONSTRAINT uq_categoria_nome UNIQUE (nome)
);

CREATE TABLE livro (
    id             BIGSERIAL       NOT NULL,
    isbn           VARCHAR(20)     NOT NULL,
    titulo         VARCHAR(150)    NOT NULL,
    editora        VARCHAR(80),
    preco_capa     NUMERIC(10,2)   NOT NULL,
    estoque_atual  INTEGER         NOT NULL,
    categoria_id   BIGINT          NOT NULL,
    CONSTRAINT pk_livro             PRIMARY KEY (id),
    CONSTRAINT uq_livro_isbn        UNIQUE (isbn),
    CONSTRAINT ck_livro_preco_capa  CHECK (preco_capa >= 0),
    CONSTRAINT ck_livro_estoque     CHECK (estoque_atual >= 0),
    CONSTRAINT fk_livro_categoria   FOREIGN KEY (categoria_id) REFERENCES categoria (id)
);

CREATE TABLE detalhe_livro (
    id              BIGSERIAL      NOT NULL,
    livro_id        BIGINT         NOT NULL,
    sinopse         VARCHAR(1000),
    numero_paginas  INTEGER,
    peso_gramas     INTEGER,
    ano_publicacao  INTEGER,
    tipo_capa       VARCHAR(10)    NOT NULL,
    CONSTRAINT pk_detalhe_livro           PRIMARY KEY (id),
    CONSTRAINT uq_detalhe_livro_livro     UNIQUE (livro_id),
    CONSTRAINT ck_detalhe_livro_tipo_capa CHECK (tipo_capa IN ('DURA', 'BROCHURA', 'DIGITAL')),
    CONSTRAINT fk_detalhe_livro_livro     FOREIGN KEY (livro_id) REFERENCES livro (id)
);

CREATE TABLE autor (
    id    BIGSERIAL     NOT NULL,
    nome  VARCHAR(120)  NOT NULL,
    CONSTRAINT pk_autor PRIMARY KEY (id)
);

CREATE TABLE livro_autor (
    livro_id  BIGINT  NOT NULL,
    autor_id  BIGINT  NOT NULL,
    CONSTRAINT pk_livro_autor       PRIMARY KEY (livro_id, autor_id),
    CONSTRAINT fk_livro_autor_livro FOREIGN KEY (livro_id) REFERENCES livro (id),
    CONSTRAINT fk_livro_autor_autor FOREIGN KEY (autor_id) REFERENCES autor (id)
);

-- Vendas

CREATE TABLE venda (
    id               BIGSERIAL    NOT NULL,
    data_hora        TIMESTAMP    NOT NULL,
    forma_pagamento  VARCHAR(20)  NOT NULL,
    cliente_id       BIGINT       NOT NULL,
    loja_id          BIGINT       NOT NULL,
    funcionario_id   BIGINT,
    CONSTRAINT pk_venda                 PRIMARY KEY (id),
    CONSTRAINT ck_venda_forma_pagamento CHECK (forma_pagamento IN ('PIX', 'CARTAO_CREDITO', 'BOLETO', 'DINHEIRO')),
    CONSTRAINT fk_venda_cliente         FOREIGN KEY (cliente_id)     REFERENCES cliente (pessoa_id),
    CONSTRAINT fk_venda_loja            FOREIGN KEY (loja_id)        REFERENCES loja (id),
    CONSTRAINT fk_venda_funcionario     FOREIGN KEY (funcionario_id) REFERENCES funcionario (pessoa_id)
);

CREATE TABLE item_venda (
    id              BIGSERIAL      NOT NULL,
    venda_id        BIGINT         NOT NULL,
    livro_id        BIGINT         NOT NULL,
    quantidade      INTEGER        NOT NULL,
    preco_unitario  NUMERIC(10,2)  NOT NULL,
    desconto        NUMERIC(10,2)  NOT NULL DEFAULT 0,
    CONSTRAINT pk_item_venda             PRIMARY KEY (id),
    CONSTRAINT uq_item_venda_venda_livro UNIQUE (venda_id, livro_id),
    CONSTRAINT ck_item_venda_quantidade  CHECK (quantidade > 0),
    CONSTRAINT ck_item_venda_preco       CHECK (preco_unitario >= 0),
    CONSTRAINT ck_item_venda_desconto    CHECK (desconto >= 0 AND desconto <= quantidade * preco_unitario),
    CONSTRAINT fk_item_venda_venda       FOREIGN KEY (venda_id) REFERENCES venda (id),
    CONSTRAINT fk_item_venda_livro       FOREIGN KEY (livro_id) REFERENCES livro (id)
);

-- Índices

CREATE INDEX ix_funcionario_loja   ON funcionario (loja_id);
CREATE INDEX ix_livro_categoria    ON livro (categoria_id);
CREATE INDEX ix_livro_autor_autor  ON livro_autor (autor_id);
CREATE INDEX ix_venda_cliente      ON venda (cliente_id);
CREATE INDEX ix_venda_loja         ON venda (loja_id);
CREATE INDEX ix_venda_funcionario  ON venda (funcionario_id);
CREATE INDEX ix_venda_data_hora    ON venda (data_hora);
CREATE INDEX ix_item_venda_livro   ON item_venda (livro_id);

COMMIT;
