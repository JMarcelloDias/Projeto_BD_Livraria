from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import pandas as pd
from mlxtend.frequent_patterns import apriori, association_rules
from mlxtend.preprocessing import TransactionEncoder
from sklearn.cluster import KMeans
from sklearn.metrics import silhouette_score
from sklearn.preprocessing import StandardScaler

from conexao import conectar

PASTA = Path(__file__).resolve().parent / "resultados"

SUPORTE_MIN_LIVRO = 0.004
SUPORTE_MIN_CATEGORIA = 0.03
CONFIANCA_MIN = 0.30

K_CANDIDATOS = range(2, 9)
SEMENTE = 42

SQL_CESTAS = """
SELECT f.num_venda,
       l.id_origem AS id_livro,
       l.titulo,
       l.categoria,
       l.departamento,
       lj.tipo_canal
FROM dw.fato_venda f
JOIN dw.dim_livro l  ON l.sk_livro = f.sk_livro
JOIN dw.dim_loja  lj ON lj.sk_loja = f.sk_loja
ORDER BY f.num_venda, l.id_origem
"""

SQL_RFM = """
WITH ref AS (
    SELECT MAX(t.data) AS data_ref
    FROM dw.fato_venda f JOIN dw.dim_tempo t ON t.sk_tempo = f.sk_tempo
)
SELECT c.id_origem                                   AS id_cliente,
       atual.nome,
       atual.cidade,
       atual.estado,
       (SELECT data_ref FROM ref) - MAX(t.data)      AS recencia_dias,
       COUNT(DISTINCT f.num_venda)                   AS frequencia,
       SUM(f.valor_liquido)::NUMERIC(12,2)           AS valor_total,
       ROUND(SUM(f.valor_liquido) / COUNT(DISTINCT f.num_venda), 2) AS ticket_medio,
       ROUND(100.0 * COUNT(DISTINCT f.num_venda) FILTER (WHERE lj.tipo_canal = 'ONLINE')
             / COUNT(DISTINCT f.num_venda), 1)       AS pct_pedidos_online
FROM dw.fato_venda f
JOIN dw.dim_cliente c     ON c.sk_cliente = f.sk_cliente
JOIN dw.dim_cliente atual ON atual.id_origem = c.id_origem AND atual.atual
JOIN dw.dim_tempo   t     ON t.sk_tempo = f.sk_tempo
JOIN dw.dim_loja    lj    ON lj.sk_loja = f.sk_loja
GROUP BY c.id_origem, atual.nome, atual.cidade, atual.estado
ORDER BY c.id_origem
"""


def exportar_bases():
    with conectar() as conn:
        cestas = pd.read_sql(SQL_CESTAS, conn)
        rfm = pd.read_sql(SQL_RFM, conn)
    cestas.to_csv(PASTA / "base_cestas.csv", index=False, encoding="utf-8")
    rfm.to_csv(PASTA / "base_rfm.csv", index=False, encoding="utf-8")
    return cestas, rfm


def nome_itens(conjunto):
    return " + ".join(sorted(conjunto))


def regras_apriori(cestas, coluna, suporte_min):
    transacoes = cestas.groupby("num_venda")[coluna].apply(lambda s: sorted(set(s))).tolist()
    te = TransactionEncoder()
    matriz = pd.DataFrame(te.fit(transacoes).transform(transacoes), columns=te.columns_)

    frequentes = apriori(matriz, min_support=suporte_min, use_colnames=True)
    regras = association_rules(frequentes, metric="confidence", min_threshold=CONFIANCA_MIN)
    regras = regras[regras["lift"] > 1].copy()

    regras["qtd_antecedente"] = regras["antecedents"].apply(len)
    regras["qtd_consequente"] = regras["consequents"].apply(len)
    regras["se_comprar"] = regras["antecedents"].apply(nome_itens)
    regras["entao_compra"] = regras["consequents"].apply(nome_itens)
    regras["vendas_com_a_regra"] = (regras["support"] * len(transacoes)).round().astype(int)
    regras = regras.sort_values(["lift", "confidence"], ascending=False)

    colunas = ["se_comprar", "entao_compra", "qtd_antecedente", "qtd_consequente",
               "vendas_com_a_regra", "support", "confidence", "lift",
               "antecedent support", "consequent support"]
    return regras[colunas].round(4), len(transacoes), len(frequentes)


def segmentar_rfm(rfm):
    X = rfm[["recencia_dias", "frequencia", "valor_total"]].astype(float)
    Z = StandardScaler().fit_transform(X)

    metricas = []
    for k in K_CANDIDATOS:
        km = KMeans(n_clusters=k, n_init=20, random_state=SEMENTE).fit(Z)
        metricas.append({"k": k, "inercia": round(km.inertia_, 2),
                         "silhueta": round(silhouette_score(Z, km.labels_), 4)})
    metricas = pd.DataFrame(metricas)
    k_escolhido = int(metricas.loc[metricas["silhueta"].idxmax(), "k"])

    km = KMeans(n_clusters=k_escolhido, n_init=20, random_state=SEMENTE).fit(Z)
    rfm = rfm.copy()
    rfm["cluster"] = km.labels_

    perfil = (rfm.groupby("cluster")
                 .agg(clientes=("id_cliente", "count"),
                      recencia_media=("recencia_dias", "mean"),
                      frequencia_media=("frequencia", "mean"),
                      valor_medio=("valor_total", "mean"),
                      ticket_medio=("ticket_medio", "mean"),
                      pct_online_medio=("pct_pedidos_online", "mean"),
                      receita_total=("valor_total", "sum"))
                 .reset_index())
    perfil["pct_clientes"] = 100 * perfil["clientes"] / perfil["clientes"].sum()
    perfil["pct_receita"] = 100 * perfil["receita_total"] / perfil["receita_total"].sum()
    perfil["segmento"] = perfil.apply(lambda p: rotular(p, perfil), axis=1)
    perfil = perfil.sort_values("valor_medio", ascending=False).round(2)

    rfm = rfm.merge(perfil[["cluster", "segmento"]], on="cluster")
    return rfm, perfil, metricas, k_escolhido


def rotular(p, perfil):
    recencia_alta = p["recencia_media"] > perfil["recencia_media"].median() * 1.5
    valor_alto = p["valor_medio"] >= perfil["valor_medio"].max()
    if recencia_alta:
        return "Em risco (sem comprar há mais tempo)"
    if valor_alto:
        return "Melhores clientes (frequentes e de alto valor)"
    return "Regulares (frequência e valor medianos)"


def graficos(rfm, metricas, k_escolhido):
    fig, ax1 = plt.subplots(figsize=(7, 4))
    ax1.plot(metricas["k"], metricas["inercia"], marker="o", color="#2a6f97")
    ax1.set_xlabel("k (número de grupos)")
    ax1.set_ylabel("Inércia", color="#2a6f97")
    ax2 = ax1.twinx()
    ax2.plot(metricas["k"], metricas["silhueta"], marker="s", color="#c8553d")
    ax2.set_ylabel("Silhueta", color="#c8553d")
    ax1.axvline(k_escolhido, color="gray", linestyle="--", linewidth=1)
    ax1.set_title(f"Escolha de k: cotovelo e silhueta (k escolhido = {k_escolhido})")
    fig.tight_layout()
    fig.savefig(PASTA / "kmeans_escolha_k.png", dpi=130)
    plt.close(fig)

    fig, ax = plt.subplots(figsize=(7, 5))
    for segmento, grupo in rfm.groupby("segmento"):
        ax.scatter(grupo["frequencia"], grupo["valor_total"], s=18 + grupo["recencia_dias"] / 4,
                   alpha=0.7, label=f"{segmento} ({len(grupo)})")
    ax.set_xlabel("Frequência (número de compras)")
    ax.set_ylabel("Valor total gasto (R$)")
    ax.set_title("Clientes por segmento RFM (tamanho do ponto = recência)")
    ax.legend(fontsize=8)
    fig.tight_layout()
    fig.savefig(PASTA / "kmeans_segmentos_rfm.png", dpi=130)
    plt.close(fig)


def main():
    PASTA.mkdir(exist_ok=True)
    cestas, rfm = exportar_bases()

    regras_livro, n_vendas, n_freq_livro = regras_apriori(cestas, "titulo", SUPORTE_MIN_LIVRO)
    regras_cat, _, n_freq_cat = regras_apriori(cestas, "categoria", SUPORTE_MIN_CATEGORIA)
    regras_livro.to_csv(PASTA / "regras_livros.csv", index=False, encoding="utf-8")
    regras_cat.to_csv(PASTA / "regras_categorias.csv", index=False, encoding="utf-8")

    rfm_seg, perfil, metricas, k = segmentar_rfm(rfm)
    rfm_seg.to_csv(PASTA / "clientes_segmentos.csv", index=False, encoding="utf-8")
    perfil.to_csv(PASTA / "perfil_clusters.csv", index=False, encoding="utf-8")
    metricas.to_csv(PASTA / "metricas_kmeans.csv", index=False, encoding="utf-8")
    graficos(rfm_seg, metricas, k)

    itens_por_venda = cestas.groupby("num_venda").size()
    simples_livro = regras_livro[(regras_livro.qtd_antecedente == 1) & (regras_livro.qtd_consequente == 1)]
    simples_cat = regras_cat[(regras_cat.qtd_antecedente == 1) & (regras_cat.qtd_consequente == 1)]

    linhas = [
        "RESUMO DA MINERAÇÃO - DW LIVRARIA",
        "",
        "[Base]",
        f"Vendas (cestas): {n_vendas}",
        f"Itens de venda: {len(cestas)}",
        f"Livros distintos vendidos: {cestas['id_livro'].nunique()}",
        f"Itens por venda: 1 = {(itens_por_venda == 1).sum()}, 2 = {(itens_por_venda == 2).sum()}, "
        f"3 = {(itens_por_venda == 3).sum()}",
        f"Clientes na base RFM: {len(rfm)}",
        "",
        "[Apriori - livros]",
        f"Suporte mínimo {SUPORTE_MIN_LIVRO} | confiança mínima {CONFIANCA_MIN} | lift > 1",
        f"Conjuntos frequentes: {n_freq_livro} | regras: {len(regras_livro)} "
        f"| regras 1 -> 1: {len(simples_livro)}",
        "Top 10 regras 1 -> 1 por lift:",
        simples_livro.head(10)[["se_comprar", "entao_compra", "vendas_com_a_regra",
                                "support", "confidence", "lift"]].to_string(index=False),
        "",
        "[Apriori - categorias]",
        f"Suporte mínimo {SUPORTE_MIN_CATEGORIA} | confiança mínima {CONFIANCA_MIN} | lift > 1",
        f"Conjuntos frequentes: {n_freq_cat} | regras: {len(regras_cat)} "
        f"| regras 1 -> 1: {len(simples_cat)}",
        "Regras 1 -> 1 por lift:",
        simples_cat[["se_comprar", "entao_compra", "vendas_com_a_regra",
                     "support", "confidence", "lift"]].to_string(index=False),
        "",
        "[K-Means RFM]",
        "Variáveis: recencia_dias, frequencia, valor_total (padronizadas com StandardScaler)",
        metricas.to_string(index=False),
        f"k escolhido pela maior silhueta: {k}",
        "",
        perfil[["segmento", "clientes", "pct_clientes", "recencia_media", "frequencia_media",
                "valor_medio", "ticket_medio", "pct_online_medio", "pct_receita"]].to_string(index=False),
    ]
    texto = "\n".join(linhas)
    (PASTA / "resumo.txt").write_text(texto + "\n", encoding="utf-8")
    print(texto)


if __name__ == "__main__":
    main()
