package br.edu.ucsal.livraria.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;

import br.edu.ucsal.livraria.model.Autor;
import br.edu.ucsal.livraria.model.Categoria;
import br.edu.ucsal.livraria.model.Cliente;
import br.edu.ucsal.livraria.model.DetalheLivro;
import br.edu.ucsal.livraria.model.Endereco;
import br.edu.ucsal.livraria.model.Funcionario;
import br.edu.ucsal.livraria.model.ItemVenda;
import br.edu.ucsal.livraria.model.Livro;
import br.edu.ucsal.livraria.model.Loja;
import br.edu.ucsal.livraria.model.Venda;
import br.edu.ucsal.livraria.model.enums.FormaPagamento;
import br.edu.ucsal.livraria.model.enums.TipoCanal;
import br.edu.ucsal.livraria.model.enums.TipoCapa;
import br.edu.ucsal.livraria.util.JPAUtil;

public class CargaDadosService {

    private static final int QTD_CLIENTES = 220;
    private static final int QTD_LIVROS = 120;
    private static final int QTD_VENDAS = 2200;

    public void executarCargaInicial() {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();

        try {
            Long qtdVendasExistentes = em.createQuery("SELECT COUNT(v) FROM Venda v", Long.class).getSingleResult();
            if (qtdVendasExistentes > 0) {
                System.out.println("[AVISO] O banco OLTP já possui " + qtdVendasExistentes + " vendas cadastradas.");
                System.out.println("Carga cancelada para evitar duplicidade.");
                return;
            }

            long inicio = System.currentTimeMillis();
            tx.begin();

            List<Loja> lojas = criarLojas(em);
            List<Categoria> categorias = criarCategorias(em);
            List<Autor> autores = criarAutores(em);
            List<Livro> livros = criarLivros(em, categorias, autores);
            List<Cliente> clientes = criarClientes(em);
            Map<Long, List<Funcionario>> funcionariosPorLoja = criarFuncionarios(em, lojas);

            em.flush();
            System.out.println("Dimensões base gravadas (6 lojas, 10 categorias, 30 autores, "
                    + livros.size() + " livros, " + clientes.size() + " clientes). Gerando vendas...");

            int totalItens = criarVendas(em, lojas, clientes, livros, funcionariosPorLoja);

            tx.commit();
            long fim = System.currentTimeMillis();

            System.out.printf("Carga OLTP concluída com sucesso em %.2f segundos!%n", (fim - inicio) / 1000.0);
            System.out.printf("Resumo: %d lojas | %d clientes | %d livros | %d vendas | %d itens de venda.%n",
                    lojas.size(), clientes.size(), livros.size(), QTD_VENDAS, totalItens);

        } catch (Exception e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw new RuntimeException("Erro na carga massiva OLTP: " + e.getMessage(), e);
        } finally {
            em.close();
        }
    }

    private List<Loja> criarLojas(EntityManager em) {
        List<Loja> lojas = new ArrayList<>();
        lojas.add(new Loja("Livraria Central Salvador", TipoCanal.FISICA, new Endereco("Av. Sete de Setembro, 120", "Salvador", "BA", "40060-001")));
        lojas.add(new Loja("Livraria Barra Shopping", TipoCanal.FISICA, new Endereco("Av. Centenário, 2992", "Salvador", "BA", "40155-151")));
        lojas.add(new Loja("Livraria Paulista", TipoCanal.FISICA, new Endereco("Av. Paulista, 1500", "São Paulo", "SP", "01310-100")));
        lojas.add(new Loja("Livraria Copacabana", TipoCanal.FISICA, new Endereco("Av. Nossa Sra. Copacabana, 500", "Rio de Janeiro", "RJ", "22020-001")));
        lojas.add(new Loja("Livraria Savassi", TipoCanal.FISICA, new Endereco("Rua Pernambuco, 1000", "Belo Horizonte", "MG", "30130-151")));
        lojas.add(new Loja("Livraria Digital E-Commerce", TipoCanal.ONLINE, new Endereco("Centro de Distribuição 01", "São Paulo", "SP", "01000-000")));

        for (Loja l : lojas) {
            em.persist(l);
        }
        return lojas;
    }

    private List<Categoria> criarCategorias(EntityManager em) {
        String[][] dados = {
                {"Engenharia de Software", "Tecnologia"},
                {"Banco de Dados", "Tecnologia"},
                {"Inteligência Artificial", "Tecnologia"},
                {"Romance Brasileiro", "Literatura"},
                {"Ficção Científica", "Literatura"},
                {"Fantasia", "Literatura"},
                {"Administração", "Negócios"},
                {"Finanças Pessoais", "Negócios"},
                {"Direito Civil", "Acadêmico"},
                {"Literatura Infantil", "Infantil"}
        };
        List<Categoria> categorias = new ArrayList<>();
        for (String[] d : dados) {
            Categoria c = new Categoria(d[0], d[1]);
            em.persist(c);
            categorias.add(c);
        }
        return categorias;
    }

    private List<Autor> criarAutores(EntityManager em) {
        String[] sobrenomes = {"Silva", "Santos", "Oliveira", "Souza", "Lima", "Costa", "Pereira", "Almeida"};
        List<Autor> autores = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            Autor a = new Autor("Autor " + i + " " + sobrenomes[i % sobrenomes.length]);
            em.persist(a);
            autores.add(a);
        }
        return autores;
    }

    private List<Livro> criarLivros(EntityManager em, List<Categoria> categorias, List<Autor> autores) {
        String[] prefixos = {"Fundamentos de", "Guia Prático de", "Introdução a", "Tópicos Avançados em", "Crônicas de", "Histórias de"};
        String[] editoras = {"Novatec", "Casa do Código", "Pearson", "Companhia das Letras", "Rocco", "Sextante"};
        TipoCapa[] capas = TipoCapa.values();

        List<Livro> livros = new ArrayList<>();
        for (int i = 1; i <= QTD_LIVROS; i++) {
            String isbn = String.format("978-85-%05d-%d", 10000 + i, i % 9);
            Categoria cat = categorias.get(i % categorias.size());
            String titulo = prefixos[i % prefixos.length] + " " + cat.getNome() + " Vol. " + i;

            // 10% das editoras nulas para o ETL tratar
            String editora = (i % 10 == 0) ? null : editoras[i % editoras.length];
            BigDecimal preco = BigDecimal.valueOf(29.90 + (i % 15) * 10.50).setScale(2, RoundingMode.HALF_UP);
            int estoque = 5000 + (i % 500);

            Livro livro = new Livro(isbn, titulo, editora, preco, estoque, cat);

            DetalheLivro detalhe = new DetalheLivro(
                    "Sinopse da obra " + titulo,
                    160 + (i * 13) % 420,
                    (i % 3 == 0) ? null : 300 + (i * 19) % 500,
                    2010 + (i % 17),
                    capas[i % capas.length],
                    livro
            );
            livro.definirDetalhe(detalhe);
            livro.adicionarAutor(autores.get(i % autores.size()));
            if (i % 2 == 0) {
                livro.adicionarAutor(autores.get((i + 7) % autores.size()));
            }

            em.persist(livro);
            livros.add(livro);
        }
        return livros;
    }

    private List<Cliente> criarClientes(EntityManager em) {
        String[] sobrenomes = {"Ferreira", "Rodrigues", "Gomes", "Martins", "Rocha", "Ribeiro"};
        String[][] cidadesUf = {
                {"Salvador", "BA"}, {"São Paulo", "SP"}, {"Rio de Janeiro", "RJ"},
                {"Belo Horizonte", "MG"}, {"Recife", "PE"}, {"Curitiba", "PR"},
                {"Porto Alegre", "RS"}, {"Fortaleza", "CE"}, {"Brasília", "DF"}, {"Manaus", "AM"}
        };

        List<Cliente> clientes = new ArrayList<>();
        Calendar cal = Calendar.getInstance();

        for (int i = 1; i <= QTD_CLIENTES; i++) {
            String nome = "Cliente " + i + " " + sobrenomes[i % sobrenomes.length];
            String cpf = String.format("%03d.%03d.%03d-%02d", i, (i * 7) % 999, (i * 13) % 999, i % 99);
            String email = "cliente" + i + "@email.com";

            String cidade = cidadesUf[i % cidadesUf.length][0];
            String uf = cidadesUf[i % cidadesUf.length][1];

            // Dados sem padronização para testar limpeza de strings no ETL
            if (i % 12 == 0) {
                cidade = "  " + cidade.toLowerCase() + "  ";
                uf = uf.toLowerCase();
            }

            Cliente c = new Cliente(nome, cpf, email, new Endereco("Rua " + i, cidade, uf, "40000-000"));
            cal.setTime(new Date());
            cal.add(Calendar.DAY_OF_YEAR, -730 + (i % 400));
            c.setDataCadastro(cal.getTime());

            em.persist(c);
            clientes.add(c);
        }
        return clientes;
    }

    private Map<Long, List<Funcionario>> criarFuncionarios(EntityManager em, List<Loja> lojas) {
        Map<Long, List<Funcionario>> mapa = new HashMap<>();
        int seq = 1;
        for (Loja loja : lojas) {
            if (loja.getTipoCanal() == TipoCanal.FISICA) {
                List<Funcionario> lista = new ArrayList<>();
                for (int k = 1; k <= 3; k++) {
                    String matricula = String.format("MAT-%04d", seq);
                    String cpf = String.format("999.%03d.000-%02d", seq, seq % 99);
                    String cargo = (k == 1) ? "Gerente" : "Vendedor";
                    Funcionario f = new Funcionario(
                            "Vendedor " + seq, cpf, "vendedor" + seq + "@livraria.com",
                            loja.getEndereco(), matricula, cargo, loja
                    );
                    em.persist(f);
                    lista.add(f);
                    seq++;
                }
                mapa.put(loja.getId(), lista);
            }
        }
        return mapa;
    }

    private int criarVendas(EntityManager em, List<Loja> lojas, List<Cliente> clientes,
                            List<Livro> livros, Map<Long, List<Funcionario>> funcionariosPorLoja) {
        Random random = new Random(42); // semente fixa para reprodutibilidade
        FormaPagamento[] pagamentos = FormaPagamento.values();
        Calendar cal = Calendar.getInstance();
        Date agora = new Date();
        int totalItens = 0;

        for (int i = 1; i <= QTD_VENDAS; i++) {
            // Distribui vendas pelos últimos 2 anos
            cal.setTime(agora);
            int diasAtras = (int) ((730.0 * (QTD_VENDAS - i)) / QTD_VENDAS);
            cal.add(Calendar.DAY_OF_YEAR, -diasAtras);
            cal.set(Calendar.HOUR_OF_DAY, 9 + random.nextInt(12));
            cal.set(Calendar.MINUTE, random.nextInt(60));

            Cliente cliente = clientes.get(random.nextInt(clientes.size()));
            Loja loja = lojas.get(random.nextInt(lojas.size()));

            Funcionario vendedor = null;
            if (loja.getTipoCanal() == TipoCanal.FISICA) {
                List<Funcionario> equipe = funcionariosPorLoja.get(loja.getId());
                vendedor = equipe.get(random.nextInt(equipe.size()));
            }

            FormaPagamento formaPag = pagamentos[random.nextInt(pagamentos.length)];
            Venda venda = new Venda(cal.getTime(), formaPag, cliente, loja, vendedor);

            // 1 a 3 livros distintos por venda
            int qtdItensVenda = 1 + (i % 3);
            int indiceBase = random.nextInt(livros.size());

            for (int k = 0; k < qtdItensVenda; k++) {
                Livro livro = livros.get((indiceBase + k) % livros.size());
                int qtd = 1 + random.nextInt(3);
                BigDecimal precoUnit = livro.getPrecoCapa();
                BigDecimal desconto = (random.nextInt(4) == 0)
                        ? precoUnit.multiply(BigDecimal.valueOf(0.10)).setScale(2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;

                venda.adicionarItem(new ItemVenda(livro, qtd, precoUnit, desconto));
                livro.setEstoqueAtual(livro.getEstoqueAtual() - qtd);
                totalItens++;
            }

            em.persist(venda);

            // Flush e clear a cada 100 vendas para manter o Hibernate rápido e leve
            if (i % 100 == 0) {
                em.flush();
                em.clear();
            }
        }
        return totalItens;
    }
}