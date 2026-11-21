package br.edu.ucsal.livraria.dao;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Fetch;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

import br.edu.ucsal.livraria.model.Cliente;
import br.edu.ucsal.livraria.model.ItemVenda;
import br.edu.ucsal.livraria.model.Livro;
import br.edu.ucsal.livraria.model.Loja;
import br.edu.ucsal.livraria.model.Venda;
import br.edu.ucsal.livraria.model.enums.FormaPagamento;
import br.edu.ucsal.livraria.model.enums.TipoCanal;
import br.edu.ucsal.livraria.util.JPAUtil;

public class VendaDAO extends GenericDAO<Venda, Long> {

    public VendaDAO() {
        super(Venda.class);
    }

    // salva uma nova venda e desconta o estoque dos livros na mesma transação
    public void registrarVendaComBaixaEstoque(Venda venda) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            for (ItemVenda item : venda.getItens()) {
                Livro livroManaged = em.find(Livro.class, item.getLivro().getId());
                if (livroManaged == null) {
                    throw new IllegalArgumentException("Livro não encontrado: ID " + item.getLivro().getId());
                }
                if (livroManaged.getEstoqueAtual() < item.getQuantidade()) {
                    throw new IllegalStateException("Estoque insuficiente para o livro '" + livroManaged.getTitulo()
                            + "'. Disponível: " + livroManaged.getEstoqueAtual());
                }
                livroManaged.setEstoqueAtual(livroManaged.getEstoqueAtual() - item.getQuantidade());
                item.setLivro(livroManaged);
            }
            em.persist(venda);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw new RuntimeException("Erro ao registrar venda: " + e.getMessage(), e);
        } finally {
            em.close();
        }
    }

    // [JPQL 1] - NamedQuery com GROUP BY e HAVING
    // essa consulta retorna o total gasto por cada cliente que gastou acima de um valor mínimo especificado ordenando os resultados pelo total gasto em ordem decrescente
    public List<Object[]> buscarTotalVendasPorClienteComHaving(BigDecimal valorMinimo) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            return em.createNamedQuery("Venda.totalPorClienteComHaving", Object[].class)
                     .setParameter("valorMinimo", valorMinimo != null ? valorMinimo : BigDecimal.ZERO)
                     .getResultList();
        } finally {
            em.close();
        }
    }

    // [JPQL 2] - Consulta com JOIN FETCH para evitar o problema N+1
    // essa consulta retorna uma lista de vendas com seus itens, clientes, lojas e funcionários carregados em uma única consulta evitando múltiplas consultas adicionais para cada venda
    public List<Venda> buscarVendasComItensJoinFetch(int limite) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT DISTINCT v FROM Venda v " +
                          "JOIN FETCH v.cliente " +
                          "JOIN FETCH v.loja " +
                          "LEFT JOIN FETCH v.funcionario " +
                          "JOIN FETCH v.itens iv " +
                          "JOIN FETCH iv.livro " +
                          "ORDER BY v.dataHora DESC";
            return em.createQuery(jpql, Venda.class)
                     .setMaxResults(limite)
                     .getResultList();
        } finally {
            em.close();
        }
    }

    // [JPQL 3] - retorna o faturamento por loja e por tipo de canal(online ou fisica)
    public List<Object[]> buscarFaturamentoPorLojaECanal() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT lj.nome, lj.tipoCanal, COUNT(DISTINCT v.id), SUM(iv.quantidade), " +
                          "SUM(iv.quantidade * iv.precoUnitario), SUM(iv.desconto), " +
                          "SUM((iv.quantidade * iv.precoUnitario) - iv.desconto) AS receitaLiquida " +
                          "FROM Venda v " +
                          "JOIN v.loja lj " +
                          "JOIN v.itens iv " +
                          "GROUP BY lj.id, lj.nome, lj.tipoCanal " +
                          "ORDER BY receitaLiquida DESC";
            return em.createQuery(jpql, Object[].class).getResultList();
        } finally {
            em.close();
        }
    }

    // [JPQL 7] - retorna as vendas realizadas em um período de datas enviado
    public List<Object[]> buscarVendasPorPeriodo(Date dataInicio, Date dataFim) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT v.id, v.dataHora, c.nome, lj.nome, v.formaPagamento, " +
                          "SUM((iv.quantidade * iv.precoUnitario) - iv.desconto) " +
                          "FROM Venda v " +
                          "JOIN v.cliente c " +
                          "JOIN v.loja lj " +
                          "JOIN v.itens iv " +
                          "WHERE v.dataHora BETWEEN :inicio AND :fim " +
                          "GROUP BY v.id, v.dataHora, c.nome, lj.nome, v.formaPagamento " +
                          "ORDER BY v.dataHora DESC";
            return em.createQuery(jpql, Object[].class)
                     .setParameter("inicio", dataInicio)
                     .setParameter("fim", dataFim)
                     .getResultList();
        } finally {
            em.close();
        }
    }

    // [JPQL 9] - retorna o desempenho dos funcionários e o total vendido por cada um agrupando por funcionário e loja
    public List<Object[]> buscarDesempenhoFuncionarios() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT f.matricula, f.nome, f.cargo, lj.nome, " +
                          "COUNT(DISTINCT v.id), " +
                          "COALESCE(SUM((iv.quantidade * iv.precoUnitario) - iv.desconto), 0) AS totalVendido " +
                          "FROM Funcionario f " +
                          "JOIN f.loja lj " +
                          "LEFT JOIN f.vendas v " +
                          "LEFT JOIN v.itens iv " +
                          "GROUP BY f.id, f.matricula, f.nome, f.cargo, lj.nome " +
                          "ORDER BY totalVendido DESC";
            return em.createQuery(jpql, Object[].class).getResultList();
        } finally {
            em.close();
        }
    }

    // [JPQL 10] - retorna as vendas agrupadas pela forma de pagamento e o Estado(UF) do cliente
    public List<Object[]> buscarResumoPorFormaPagamentoEUf() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT v.formaPagamento, c.endereco.estado, COUNT(DISTINCT v.id), " +
                          "SUM(iv.quantidade), SUM((iv.quantidade * iv.precoUnitario) - iv.desconto) AS receitaLiquida " +
                          "FROM Venda v " +
                          "JOIN v.cliente c " +
                          "JOIN v.itens iv " +
                          "GROUP BY v.formaPagamento, c.endereco.estado " +
                          "ORDER BY v.formaPagamento ASC, receitaLiquida DESC";
            return em.createQuery(jpql, Object[].class).getResultList();
        } finally {
            em.close();
        }
    }

    // Criteria API 2 
    // essa criteria permite buscar vendas com base em múltiplos critérios opcionais, incluindo o tipo de canal da loja, a forma de pagamento, o estado do cliente e um intervalo de datas. A consulta é construída dinamicamente com base nos parâmetros fornecidos.
    public List<Venda> buscarVendasComFiltroDinamicoCriteria(
            TipoCanal tipoCanal,
            FormaPagamento formaPagamento,
            String ufCliente,
            Date dataInicio,
            Date dataFim) {

        EntityManager em = JPAUtil.getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Venda> cq = cb.createQuery(Venda.class);
            Root<Venda> venda = cq.from(Venda.class);

            Fetch<Venda, Cliente> fetchCliente = venda.fetch("cliente", JoinType.INNER);
            Fetch<Venda, Loja> fetchLoja = venda.fetch("loja", JoinType.INNER);
            venda.fetch("funcionario", JoinType.LEFT);
            Fetch<Venda, ItemVenda> fetchItens = venda.fetch("itens", JoinType.LEFT);
            fetchItens.fetch("livro", JoinType.LEFT);

            @SuppressWarnings("unchecked")
            Join<Venda, Cliente> joinCliente = (Join<Venda, Cliente>) fetchCliente;
            @SuppressWarnings("unchecked")
            Join<Venda, Loja> joinLoja = (Join<Venda, Loja>) fetchLoja;

            List<Predicate> predicates = new ArrayList<>();

            if (tipoCanal != null) {
                predicates.add(cb.equal(joinLoja.get("tipoCanal"), tipoCanal));
            }
            if (formaPagamento != null) {
                predicates.add(cb.equal(venda.get("formaPagamento"), formaPagamento));
            }
            if (ufCliente != null && !ufCliente.trim().isEmpty()) {
                predicates.add(cb.equal(
                        cb.upper(joinCliente.get("endereco").get("estado")),
                        ufCliente.trim().toUpperCase()));
            }
            if (dataInicio != null) {
                predicates.add(cb.greaterThanOrEqualTo(venda.get("dataHora"), dataInicio));
            }
            if (dataFim != null) {
                predicates.add(cb.lessThanOrEqualTo(venda.get("dataHora"), dataFim));
            }

            cq.select(venda)
              .distinct(true)
              .where(predicates.toArray(new Predicate[0]))
              .orderBy(cb.desc(venda.get("dataHora")));

            return em.createQuery(cq).getResultList();
        } finally {
            em.close();
        }
    }

    // Criteria API 3
    // essa criteria permite buscar clientes com base em múltiplos critérios opcionais, incluindo nome parcial, cidade parcial, estado (UF) e se o cliente possui histórico de compras
    public List<Cliente> buscarClientesComFiltroDinamicoCriteria(
            String nomeParcial,
            String cidadeParcial,
            String estadoUf,
            boolean apenasComCompras) {

        EntityManager em = JPAUtil.getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Cliente> cq = cb.createQuery(Cliente.class);
            Root<Cliente> cliente = cq.from(Cliente.class);

            List<Predicate> predicates = new ArrayList<>();

            if (nomeParcial != null && !nomeParcial.trim().isEmpty()) {
                predicates.add(cb.like(
                        cb.lower(cliente.get("nome")),
                        "%" + nomeParcial.trim().toLowerCase() + "%"));
            }
            if (cidadeParcial != null && !cidadeParcial.trim().isEmpty()) {
                predicates.add(cb.like(
                        cb.lower(cliente.get("endereco").get("cidade")),
                        "%" + cidadeParcial.trim().toLowerCase() + "%"));
            }
            if (estadoUf != null && !estadoUf.trim().isEmpty()) {
                predicates.add(cb.equal(
                        cb.upper(cliente.get("endereco").get("estado")),
                        estadoUf.trim().toUpperCase()));
            }
            if (apenasComCompras) {
                predicates.add(cb.isNotEmpty(cliente.get("vendas")));
            }

            cq.select(cliente)
              .distinct(true)
              .where(predicates.toArray(new Predicate[0]))
              .orderBy(cb.asc(cliente.get("nome")));

            return em.createQuery(cq).getResultList();
        } finally {
            em.close();
        }
    }
}