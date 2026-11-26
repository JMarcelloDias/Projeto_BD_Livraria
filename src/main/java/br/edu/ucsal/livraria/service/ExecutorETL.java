package br.edu.ucsal.livraria.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;

import br.edu.ucsal.livraria.util.JPAUtil;

public class ExecutorETL {

    private static final String[] TABELAS_MONITORADAS = {
            "dw.dim_tempo", "dw.dim_livro", "dw.dim_cliente", "dw.dim_loja", "dw.dim_vendedor", "dw.fato_venda",
            "dw_floco.dim_tempo", "dw_floco.dim_livro", "dw_floco.dim_cliente", "dw_floco.dim_loja", "dw_floco.fato_venda"
    };

    public void executarETLIncremental() {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();

        try {
            long inicio = System.currentTimeMillis();

            // Contagem antes da carga
            Map<String, Long> antes = coletarContagens(em);

            // Executa o pipeline ETL no PostgreSQL
            tx.begin();
            em.createNativeQuery("DO $$ BEGIN PERFORM staging.executar_etl(); END $$;").executeUpdate();

            // Contagem depois da carga
            Map<String, Long> depois = coletarContagens(em);

            // Registra na tabela de auditoria dw.etl_log
            Number proximoExec = (Number) em.createNativeQuery("SELECT COALESCE(MAX(id_execucao), 0) + 1 FROM dw.etl_log").getSingleResult();
            int idExecucao = proximoExec.intValue();

            for (String tabela : TABELAS_MONITORADAS) {
                long qtdAntes = antes.get(tabela);
                long qtdDepois = depois.get(tabela);
                em.createNativeQuery(
                                "INSERT INTO dw.etl_log (id_execucao, tabela, linhas_antes, linhas_depois, linhas_inseridas) " +
                                        "VALUES (:exec, :tab, :antes, :depois, :novos)")
                        .setParameter("exec", idExecucao)
                        .setParameter("tab", tabela)
                        .setParameter("antes", qtdAntes)
                        .setParameter("depois", qtdDepois)
                        .setParameter("novos", qtdDepois - qtdAntes)
                        .executeUpdate();
            }
            tx.commit();

            Number vendasExtraidas = (Number) em.createNativeQuery(
                    "SELECT COUNT(DISTINCT num_venda) FROM staging.stg_venda_item").getSingleResult();
            System.out.printf("Linhas na fato_venda antes: %d | Novas vendas extraídas: %d | Linhas na fato_venda depois: %d%n",
                    antes.get("dw.fato_venda"), vendasExtraidas.longValue(), depois.get("dw.fato_venda"));

            long fim = System.currentTimeMillis();

            // Relatório de validação no console
            System.out.printf("%n=== VALIDAÇÃO DO ETL (EXECUÇÃO #%d | %.2f s) ===%n", idExecucao, (fim - inicio) / 1000.0);
            System.out.printf("%-22s | %8s | %8s | %8s%n", "Tabela", "Antes", "Depois", "Novos");
            System.out.println("-----------------------+----------+----------+---------");
            for (String tabela : TABELAS_MONITORADAS) {
                long qAntes = antes.get(tabela);
                long qDepois = depois.get(tabela);
                System.out.printf("%-22s | %8d | %8d | %+8d%n", tabela, qAntes, qDepois, (qDepois - qAntes));
            }

            // Validação financeira OLTP vs DW
            BigDecimal somaOltp = (BigDecimal) em.createNativeQuery(
                    "SELECT COALESCE(SUM((quantidade * preco_unitario) - desconto), 0) FROM public.item_venda").getSingleResult();
            BigDecimal somaDw = (BigDecimal) em.createNativeQuery(
                    "SELECT COALESCE(SUM(valor_liquido), 0) FROM dw.fato_venda").getSingleResult();
            BigDecimal somaFloco = (BigDecimal) em.createNativeQuery(
                    "SELECT COALESCE(SUM(valor_liquido), 0) FROM dw_floco.fato_venda").getSingleResult();

            System.out.println("-------------------------------------------------------");
            System.out.printf("Soma Líquida OLTP     : R$ %.2f%n", somaOltp);
            System.out.printf("Soma Líquida DW       : R$ %.2f%n", somaDw);
            System.out.printf("Soma Líquida DW Floco : R$ %.2f%n", somaFloco);
            System.out.println("Integridade Financeira: " + (somaOltp.compareTo(somaDw) == 0 && somaOltp.compareTo(somaFloco) == 0 ? "[OK]" : "[DIVERGÊNCIA]"));

        } catch (Exception e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw new RuntimeException("Erro ao executar ETL: " + e.getMessage(), e);
        } finally {
            em.close();
        }
    }

    private Map<String, Long> coletarContagens(EntityManager em) {
        Map<String, Long> mapa = new LinkedHashMap<>();
        for (String tabela : TABELAS_MONITORADAS) {
            Number n = (Number) em.createNativeQuery("SELECT COUNT(*) FROM " + tabela).getSingleResult();
            mapa.put(tabela, n.longValue());
        }
        return mapa;
    }
}