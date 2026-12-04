# Análise de BI e mineração

Esta pasta tem a parte de análise do DW: o comparativo de tempo entre OLTP, estrela e floco de neve, e a mineração de dados (Apriori e K-Means/RFM). As consultas OLAP ficam em `sql/05_consultas_olap.sql`.

## Pré-requisitos

O banco `livraria_oltp` precisa estar populado e com o ETL executado (opções 4 e 6 do menu, ou os scripts `01` a `04` mais a carga). Depois instale as dependências Python:

```
pip install -r analise/requirements.txt
```

A conexão usa os mesmos dados do `persistence.xml` (localhost:5432, usuário `postgres`). Para outro servidor ou senha, defina `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER` e `PGPASSWORD` antes de rodar.

## Como rodar

```
psql -U postgres -d livraria_oltp -f sql/05_consultas_olap.sql
python analise/medir_tempos.py 30
python analise/mineracao.py
```

`medir_tempos.py` lê as consultas T1 e T2 do `05_consultas_olap.sql`, roda cada versão 5 vezes para aquecer o cache e depois mede 30 execuções. Grava a mediana do tempo no servidor (EXPLAIN ANALYZE) e no cliente.

`mineracao.py` exporta as bases do DW para CSV, roda o Apriori nas cestas de cada venda (por livro e por categoria) e o K-Means sobre recência, frequência e valor de cada cliente. O k é escolhido pela maior silhueta entre 2 e 8.

## Arquivos em `resultados/`

| Arquivo | Conteúdo |
|---|---|
| `saida_consultas_olap.txt` | Saída do psql para as consultas O1 a O10 e T1/T2 |
| `tempos_oltp_estrela_floco.csv` | Tempos do comparativo OLTP x estrela x floco |
| `base_cestas.csv` | Base exportada do DW: um item vendido por linha |
| `base_rfm.csv` | Base exportada do DW: um cliente por linha com R, F e M |
| `regras_livros.csv` | Regras de associação entre livros |
| `regras_categorias.csv` | Regras de associação entre categorias |
| `metricas_kmeans.csv` | Inércia e silhueta para k de 2 a 8 |
| `perfil_clusters.csv` | Média de R, F, M e participação na receita de cada grupo |
| `clientes_segmentos.csv` | Cada cliente com o grupo e o segmento atribuídos |
| `kmeans_escolha_k.png`, `kmeans_segmentos_rfm.png` | Gráficos do K-Means |
| `resumo.txt` | Resumo de tudo acima |

Os resultados versionados foram gerados com a carga padrão do `CargaDadosService` (220 clientes, 120 livros, 2.200 vendas, semente 42) executada em 04/12/2026. Como as datas das vendas são relativas ao dia da carga, os anos e a recência mudam se a carga for refeita em outra data.

## Observação sobre os dados

Os dados são sintéticos. O `CargaDadosService` monta cada venda com 1 a 3 livros de índice consecutivo (Vol. N, N+1, N+2), e o livro N pertence à categoria N mod 10. Por isso as regras mais fortes ligam volumes vizinhos e categorias vizinhas na lista de cadastro. O Apriori encontrou corretamente o padrão que existe na base; num cenário real o mesmo procedimento mostraria as combinações que os clientes de fato fazem.
