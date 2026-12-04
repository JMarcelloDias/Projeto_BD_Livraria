import csv
import re
import statistics
import sys
import time
from pathlib import Path

from conexao import conectar

RAIZ = Path(__file__).resolve().parent.parent
ARQUIVO_SQL = RAIZ / "sql" / "05_consultas_olap.sql"
SAIDA = Path(__file__).resolve().parent / "resultados" / "tempos_oltp_estrela_floco.csv"

AQUECIMENTO = 5


def ler_consultas():
    texto = ARQUIVO_SQL.read_text(encoding="utf-8")
    partes = re.split(r"^-- (T\d-(?:OLTP|ESTRELA|FLOCO)):.*$", texto, flags=re.M)
    consultas = {}
    for nome, corpo in zip(partes[1::2], partes[2::2]):
        linhas = [l for l in corpo.splitlines() if not l.strip().startswith("--")]
        sql = "\n".join(linhas).strip()
        consultas[nome] = sql[: sql.index(";")]
    return consultas


def contar_juncoes(sql):
    return len(re.findall(r"\bJOIN\b", sql, flags=re.I))


def medir(cur, sql, repeticoes):
    for _ in range(AQUECIMENTO):
        cur.execute(sql)
        cur.fetchall()

    tempos_cliente = []
    for _ in range(repeticoes):
        inicio = time.perf_counter()
        cur.execute(sql)
        cur.fetchall()
        tempos_cliente.append((time.perf_counter() - inicio) * 1000)

    tempos_servidor = []
    for _ in range(repeticoes):
        cur.execute("EXPLAIN (ANALYZE, FORMAT JSON) " + sql)
        plano = cur.fetchone()[0][0]
        tempos_servidor.append(plano["Execution Time"])

    cur.execute(sql)
    linhas = len(cur.fetchall())
    return tempos_cliente, tempos_servidor, linhas


def main():
    repeticoes = int(sys.argv[1]) if len(sys.argv) > 1 else 30
    consultas = ler_consultas()

    resultados = []
    with conectar() as conn, conn.cursor() as cur:
        for nome, sql in consultas.items():
            cliente, servidor, linhas = medir(cur, sql, repeticoes)
            pergunta, modelo = nome.split("-")
            resultados.append({
                "consulta": pergunta,
                "modelo": modelo,
                "juncoes": contar_juncoes(sql),
                "linhas_resultado": linhas,
                "repeticoes": repeticoes,
                "tempo_servidor_mediana_ms": round(statistics.median(servidor), 3),
                "tempo_servidor_media_ms": round(statistics.mean(servidor), 3),
                "tempo_cliente_mediana_ms": round(statistics.median(cliente), 3),
            })

    SAIDA.parent.mkdir(exist_ok=True)
    with SAIDA.open("w", newline="", encoding="utf-8") as f:
        escritor = csv.DictWriter(f, fieldnames=resultados[0].keys())
        escritor.writeheader()
        escritor.writerows(resultados)

    print(f"{'Consulta':<9}{'Modelo':<9}{'Junções':>8}{'Linhas':>8}"
          f"{'Servidor (mediana)':>21}{'Cliente (mediana)':>20}")
    for r in resultados:
        print(f"{r['consulta']:<9}{r['modelo']:<9}{r['juncoes']:>8}{r['linhas_resultado']:>8}"
              f"{r['tempo_servidor_mediana_ms']:>18.3f} ms{r['tempo_cliente_mediana_ms']:>17.3f} ms")
    print(f"\nResultado salvo em {SAIDA.relative_to(RAIZ)}")


if __name__ == "__main__":
    main()
