package br.edu.ucsal.livraria.view;

import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Scanner;

import br.edu.ucsal.livraria.dao.GenericDAO;
import br.edu.ucsal.livraria.dao.LivroDAO;
import br.edu.ucsal.livraria.dao.VendaDAO;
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

public class MenuConsole {

    private static final Scanner scanner = new Scanner(System.in);
    private static final LivroDAO livroDAO = new LivroDAO();
    private static final VendaDAO vendaDAO = new VendaDAO();
    private static final GenericDAO<Cliente, Long> clienteDAO = new GenericDAO<>(Cliente.class);
    private static final GenericDAO<Categoria, Long> categoriaDAO = new GenericDAO<>(Categoria.class);
    private static final GenericDAO<Loja, Long> lojaDAO = new GenericDAO<>(Loja.class);
    private static final GenericDAO<Funcionario, Long> funcionarioDAO = new GenericDAO<>(Funcionario.class);

    public static void main(String[] args) {
        System.out.println("Inicializando conexão com o Banco de Dados via JPA/Hibernate...");
        JPAUtil.getEntityManager().close();

        int opcao = -1;
        while (opcao != 0) {
            exibirMenuPrincipal();
            opcao = lerInteiro("Escolha uma opção: ");

            try {
                switch (opcao) {
                    case 1:
                        menuCrudLivro();
                        break;
                    case 2:
                        menuCrudCliente();
                        break;
                    case 3:
                        registrarVendaAoVivo();
                        break;
                    case 4:
                        executarCargaInicialOLTP();
                        break;
                    case 5:
                        menuConsultasJpqlCriteria();
                        break;
                    case 6:
                        executarProcessoETL();
                        break;
                    case 0:
                        System.out.println("\nEncerrando o sistema e fechando conexões JPA...");
                        JPAUtil.closeEntityManagerFactory();
                        System.out.println("Sistema finalizado com sucesso!");
                        break;
                    default:
                        System.out.println("\n[!] Opção inválida. Tente novamente.");
                }
            } catch (Exception e) {
                System.err.println("\n[ERRO NA OPERAÇÃO]: " + e.getMessage());
            }
        }
        scanner.close();
    }

    private static void exibirMenuPrincipal() {
        System.out.println("\n==============================================================");
        System.out.println("   SISTEMA LIVRARIA FÍSICA & ONLINE");
        System.out.println("==============================================================");
        System.out.println(" [1] CRUD de Livros");
        System.out.println(" [2] CRUD de Clientes");
        System.out.println(" [3] Registrar Nova Venda");
        System.out.println(" [4] Executar Carga Massiva de Dados OLTP");
        System.out.println(" [5] Executar Consultas Analíticas OLTP (10 JPQL + 3 Criteria)");
        System.out.println(" [6] Executar ETL Incremental");
        System.out.println(" [0] Sair");
        System.out.println("==============================================================");
    }

    private static void menuCrudLivro() {
        int op = -1;
        while (op != 0) {
            System.out.println("\n--- [CRUD DE LIVROS] ---");
            System.out.println("1. Cadastrar novo Livro");
            System.out.println("2. Listar todos os Livros");
            System.out.println("3. Buscar Livro por ID");
            System.out.println("4. Atualizar preço/estoque do Livro");
            System.out.println("5. Remover Livro");
            System.out.println("0. Voltar ao Menu Principal");
            op = lerInteiro("Opção: ");

            switch (op) {
                case 1:
                    System.out.print("ISBN: ");
                    String isbn = scanner.nextLine();
                    System.out.print("Título: ");
                    String titulo = scanner.nextLine();
                    System.out.print("Editora: ");
                    String editora = scanner.nextLine();
                    BigDecimal preco = lerBigDecimal("Preço de Capa (ex: 59.90): ");
                    int estoque = lerInteiro("Quantidade em Estoque: ");

                    Categoria categoria = selecionarOuCriarCategoria();
                    Livro novoLivro = new Livro(isbn, titulo, editora, preco, estoque, categoria);

                    System.out.print("Deseja informar os Detalhes do Livro (@OneToOne)? (S/N): ");
                    if (scanner.nextLine().trim().equalsIgnoreCase("S")) {
                        System.out.print("Sinopse: ");
                        String sinopse = scanner.nextLine();
                        int paginas = lerInteiro("Número de páginas: ");
                        int peso = lerInteiro("Peso em gramas: ");
                        int ano = lerInteiro("Ano de publicação: ");
                        TipoCapa tipoCapa = lerTipoCapa();
                        DetalheLivro detalhe = new DetalheLivro(sinopse, paginas, peso, ano, tipoCapa, novoLivro);
                        novoLivro.definirDetalhe(detalhe);
                    }

                    livroDAO.salvar(novoLivro);
                    System.out.println("Livro salvo com ID: " + novoLivro.getId());
                    break;

                case 2:
                    List<Livro> livros = livroDAO.listarTodos();
                    System.out.println("\n--- Lista de Livros (" + livros.size() + " encontrados) ---");
                    livros.forEach(System.out::println);
                    break;

                case 3:
                    Long idBusca = (long) lerInteiro("Digite o ID do Livro: ");
                    Livro encontrado = livroDAO.buscarPorId(idBusca);
                    System.out.println(encontrado != null ? encontrado : "Livro não encontrado.");
                    break;

                case 4:
                    Long idUpdate = (long) lerInteiro("Digite o ID do Livro para atualizar: ");
                    Livro livroExistente = livroDAO.buscarPorId(idUpdate);
                    if (livroExistente == null) {
                        System.out.println("Livro não encontrado.");
                    } else {
                        System.out.println("Editando: " + livroExistente.getTitulo());
                        BigDecimal novoPreco = lerBigDecimal("Novo Preço (Atual: " + livroExistente.getPrecoCapa() + "): ");
                        int novoEstoque = lerInteiro("Novo Estoque (Atual: " + livroExistente.getEstoqueAtual() + "): ");
                        livroExistente.setPrecoCapa(novoPreco);
                        livroExistente.setEstoqueAtual(novoEstoque);
                        livroDAO.atualizar(livroExistente);
                        System.out.println("Livro atualizado!");
                    }
                    break;

                case 5:
                    Long idDelete = (long) lerInteiro("Digite o ID do Livro para remover: ");
                    livroDAO.remover(idDelete);
                    System.out.println("Operação de remoção concluída.");
                    break;
            }
        }
    }

    private static Categoria selecionarOuCriarCategoria() {
        List<Categoria> categorias = categoriaDAO.listarTodos();
        if (!categorias.isEmpty()) {
            System.out.println("\nCategorias disponíveis:");
            categorias.forEach(System.out::println);
            long idCat = lerInteiro("Digite o ID da Categoria (ou 0 para cadastrar uma nova): ");
            if (idCat > 0) {
                Categoria cat = categoriaDAO.buscarPorId(idCat);
                if (cat != null) return cat;
            }
        }
        System.out.print("Nome da nova Categoria (ex: Tecnologia, Ficção): ");
        String nomeCat = scanner.nextLine();
        System.out.print("Departamento (ex: Acadêmico, Literatura): ");
        String deptoCat = scanner.nextLine();
        Categoria novaCat = new Categoria(nomeCat, deptoCat);
        categoriaDAO.salvar(novaCat);
        return novaCat;
    }

    private static void menuCrudCliente() {
        int op = -1;
        while (op != 0) {
            System.out.println("\n--- [CRUD DE CLIENTES] ---");
            System.out.println("1. Cadastrar novo Cliente");
            System.out.println("2. Listar todos os Clientes");
            System.out.println("3. Atualizar Cidade/Estado do Cliente");
            System.out.println("4. Remover Cliente");
            System.out.println("0. Voltar ao Menu Principal");
            op = lerInteiro("Opção: ");

            switch (op) {
                case 1:
                    System.out.print("Nome completo: ");
                    String nome = scanner.nextLine();
                    System.out.print("CPF (apenas números): ");
                    String cpf = scanner.nextLine();
                    System.out.print("E-mail: ");
                    String email = scanner.nextLine();
                    System.out.print("Logradouro (Rua/Av e Nº): ");
                    String logradouro = scanner.nextLine();
                    System.out.print("Cidade: ");
                    String cidade = scanner.nextLine();
                    System.out.print("Estado (UF, ex: BA): ");
                    String uf = scanner.nextLine();
                    System.out.print("CEP: ");
                    String cep = scanner.nextLine();

                    Endereco end = new Endereco(logradouro, cidade, uf, cep);
                    Cliente novoCliente = new Cliente(nome, cpf, email, end);
                    clienteDAO.salvar(novoCliente);
                    System.out.println("Cliente cadastrado com ID: " + novoCliente.getId());
                    break;

                case 2:
                    List<Cliente> clientes = clienteDAO.listarTodos();
                    System.out.println("\n--- Lista de Clientes (" + clientes.size() + " encontrados) ---");
                    clientes.forEach(System.out::println);
                    break;

                case 3:
                    Long idCli = (long) lerInteiro("Digite o ID do Cliente que mudou de cidade: ");
                    Cliente cli = clienteDAO.buscarPorId(idCli);
                    if (cli == null) {
                        System.out.println("Cliente não encontrado.");
                    } else {
                        System.out.println("Cliente atual: " + cli);
                        System.out.print("Nova Cidade: ");
                        String novaCidade = scanner.nextLine();
                        System.out.print("Novo Estado (UF): ");
                        String novoEstado = scanner.nextLine();

                        if (cli.getEndereco() == null) {
                            cli.setEndereco(new Endereco("", novaCidade, novoEstado, ""));
                        } else {
                            cli.getEndereco().setCidade(novaCidade);
                            cli.getEndereco().setEstado(novoEstado);
                        }
                        clienteDAO.atualizar(cli);
                        System.out.println("Endereço atualizado no OLTP!");
                    }
                    break;

                case 4:
                    Long idRem = (long) lerInteiro("Digite o ID do Cliente para remover: ");
                    clienteDAO.remover(idRem);
                    System.out.println("Cliente removido.");
                    break;
            }
        }
    }

    private static void registrarVendaAoVivo() {
        System.out.println("\n--- [REGISTRAR NOVA VENDA AO VIVO] ---");

        Long idCliente = (long) lerInteiro("ID do Cliente: ");
        Cliente cliente = clienteDAO.buscarPorId(idCliente);
        if (cliente == null) {
            System.out.println("[!] Cliente não encontrado.");
            return;
        }

        List<Loja> lojas = lojaDAO.listarTodos();
        if (lojas.isEmpty()) {
            System.out.println("[!] Nenhuma loja cadastrada.");
            return;
        }
        lojas.forEach(System.out::println);
        Long idLoja = (long) lerInteiro("ID da Loja: ");
        Loja loja = lojaDAO.buscarPorId(idLoja);
        if (loja == null) {
            System.out.println("[!] Loja não encontrada.");
            return;
        }

        Funcionario funcionario = null;
        long idFunc = lerInteiro("ID do Funcionário/Vendedor (ou 0 para venda online sem vendedor): ");
        if (idFunc > 0) {
            funcionario = funcionarioDAO.buscarPorId(idFunc);
        }

        FormaPagamento formaPagamento = lerFormaPagamento();
        Venda novaVenda = new Venda(new Date(), formaPagamento, cliente, loja, funcionario);

        boolean adicionandoItens = true;
        while (adicionandoItens) {
            Long idLivro = (long) lerInteiro("ID do Livro: ");
            Livro livro = livroDAO.buscarPorId(idLivro);
            if (livro == null) {
                System.out.println("[!] Livro não encontrado.");
            } else {
                int qtd = lerInteiro("Quantidade: ");
                BigDecimal desconto = lerBigDecimal("Desconto no item (0 para sem desconto): ");
                ItemVenda item = new ItemVenda(livro, qtd, livro.getPrecoCapa(), desconto);
                novaVenda.adicionarItem(item);
            }
            System.out.print("Adicionar outro livro nesta venda? (S/N): ");
            adicionandoItens = scanner.nextLine().trim().equalsIgnoreCase("S");
        }

        if (!novaVenda.getItens().isEmpty()) {
            vendaDAO.registrarVendaComBaixaEstoque(novaVenda);
            System.out.printf("Venda registrada com ID: %d | Total Líquido: R$ %.2f%n",
                    novaVenda.getId(), novaVenda.calcularValorLiquidoTotal());
        }
    }

    private static void executarCargaInicialOLTP() {
        System.out.println("\n--- [CARGA MASSIVA DE DADOS OLTP] ---");
        System.out.println("Gerando no mínimo 200 clientes, 100 livros, 5 lojas (físicas e online) e 2.000 vendas...");
        System.out.println("[INTEGRAÇÃO]: Ponto de chamada pronto para CargaDadosService (Branch: feat/carga-oltp-e-etl).");
    }

    private static void menuConsultasJpqlCriteria() {
        int op = -1;
        while (op != 0) {
            System.out.println("\n--- [CONSULTAS ANALÍTICAS OLTP: 10 JPQL + 3 CRITERIA] ---");
            System.out.println("1.  [JPQL 01] Total de vendas por cliente com HAVING (NamedQuery)");
            System.out.println("2.  [JPQL 02] Vendas com itens carregados via JOIN FETCH (Evita N+1)");
            System.out.println("3.  [JPQL 03] Faturamento por Loja e Tipo de Canal (FISICA vs ONLINE)");
            System.out.println("4.  [JPQL 04] Ranking dos Top Livros Mais Vendidos");
            System.out.println("5.  [JPQL 05] Faturamento por Categoria e Departamento");
            System.out.println("6.  [JPQL 06] Busca textual de Livros por Título, Editora ou Autor (LIKE)");
            System.out.println("7.  [JPQL 07] Vendas realizadas por Período de Datas (BETWEEN)");
            System.out.println("8.  [JPQL 08] Livros com Preço de Capa acima da Média Geral (Subquery)");
            System.out.println("9.  [JPQL 09] Desempenho e Vendas por Funcionário/Vendedor (LEFT JOIN)");
            System.out.println("10. [JPQL 10] Resumo de Vendas por Forma de Pagamento e Estado (UF)");
            System.out.println("11. [Criteria 01] Filtro Dinâmico de Livros (preço, categoria, capa, estoque)");
            System.out.println("12. [Criteria 02] Filtro Dinâmico de Vendas (canal, pagamento, UF, período)");
            System.out.println("13. [Criteria 03] Filtro Dinâmico de Clientes (nome, cidade, UF, com compras)");
            System.out.println("0.  Voltar ao Menu Principal");
            op = lerInteiro("Escolha a consulta: ");

            switch (op) {
                case 1:
                    BigDecimal min = lerBigDecimal("Valor mínimo gasto (ex: 100.00): ");
                    for (Object[] r : vendaDAO.buscarTotalVendasPorClienteComHaving(min)) {
                        System.out.printf("Cliente: %-30s | Pedidos: %4d | Total Gasto: R$ %.2f%n", r[0], r[1], r[2]);
                    }
                    break;
                case 2:
                    int lim = lerInteiro("Quantidade máxima de vendas para listar (ex: 10): ");
                    for (Venda v : vendaDAO.buscarVendasComItensJoinFetch(lim)) {
                        System.out.printf("Venda #%d | Data: %tF | Cliente: %s | Loja: %s (%s) | Total: R$ %.2f%n",
                                v.getId(), v.getDataHora(), v.getCliente().getNome(),
                                v.getLoja().getNome(), v.getLoja().getTipoCanal(), v.calcularValorLiquidoTotal());
                        for (ItemVenda iv : v.getItens()) {
                            System.out.printf("   -> Livro: %-35s | Qtd: %2d | Unit: R$ %6.2f | Desc: R$ %5.2f%n",
                                    iv.getLivro().getTitulo(), iv.getQuantidade(), iv.getPrecoUnitario(), iv.getDesconto());
                        }
                    }
                    break;
                case 3:
                    for (Object[] r : vendaDAO.buscarFaturamentoPorLojaECanal()) {
                        System.out.printf("Loja: %-28s | Canal: %-6s | Vendas: %4d | Qtd: %5d | Bruto: R$ %10.2f | Desc: R$ %8.2f | Líquido: R$ %10.2f%n",
                                r[0], r[1], r[2], r[3], r[4], r[5], r[6]);
                    }
                    break;
                case 4:
                    int topN = lerInteiro("Top N livros (ex: 10): ");
                    for (Object[] r : livroDAO.buscarRankingLivrosMaisVendidos(topN)) {
                        System.out.printf("ID: %4d | Título: %-35s | Categoria: %-18s | Qtd: %5d | Líquido: R$ %.2f%n",
                                r[0], r[1], r[2], r[3], r[4]);
                    }
                    break;
                case 5:
                    for (Object[] r : livroDAO.buscarFaturamentoPorCategoriaEDepartamento()) {
                        System.out.printf("Depto: %-15s | Categoria: %-20s | Títulos: %3d | Qtd: %5d | Preço Médio: R$ %6.2f | Líquido: R$ %.2f%n",
                                r[0], r[1], r[2], r[3], r[4], r[5]);
                    }
                    break;
                case 6:
                    System.out.print("Termo (Título, Editora ou Autor): ");
                    for (Object[] r : livroDAO.buscarPorTermoTituloEditoraOuAutor(scanner.nextLine())) {
                        System.out.printf("ID: %4d | ISBN: %-15s | Título: %-32s | Editora: %-18s | Preço: R$ %6.2f | Cat: %-15s | Capa: %s%n",
                                r[0], r[1], r[2], r[3], r[4], r[5], r[6]);
                    }
                    break;
                case 7:
                    Date ini = lerData("Data inicial (dd/MM/yyyy): ");
                    Date fim = lerData("Data final (dd/MM/yyyy): ");
                    for (Object[] r : vendaDAO.buscarVendasPorPeriodo(ini, fim)) {
                        System.out.printf("Venda #%d | Data: %tF | Cliente: %-25s | Loja: %-22s | Pagto: %-14s | Líquido: R$ %.2f%n",
                                r[0], r[1], r[2], r[3], r[4], r[5]);
                    }
                    break;
                case 8:
                    for (Livro l : livroDAO.buscarLivrosComPrecoAcimaDaMedia()) {
                        System.out.printf("ID: %4d | Título: %-35s | Categoria: %-18s | Preço: R$ %.2f%n",
                                l.getId(), l.getTitulo(), l.getCategoria().getNome(), l.getPrecoCapa());
                    }
                    break;
                case 9:
                    for (Object[] r : vendaDAO.buscarDesempenhoFuncionarios()) {
                        System.out.printf("Matrícula: %-10s | Nome: %-25s | Cargo: %-18s | Loja: %-22s | Vendas: %4d | Total: R$ %.2f%n",
                                r[0], r[1], r[2], r[3], r[4], r[5]);
                    }
                    break;
                case 10:
                    for (Object[] r : vendaDAO.buscarResumoPorFormaPagamentoEUf()) {
                        System.out.printf("Pagamento: %-15s | UF: %-2s | Pedidos: %4d | Exemplares: %5d | Líquido: R$ %.2f%n",
                                r[0], r[1], r[2], r[3], r[4]);
                    }
                    break;
                case 11:
                    System.out.print("Parte do Título (ENTER p/ ignorar): ");
                    String tit = scanner.nextLine();
                    System.out.print("Categoria (ENTER p/ ignorar): ");
                    String cat = scanner.nextLine();
                    BigDecimal pMin = lerBigDecimalOpcional("Preço mínimo (ENTER p/ ignorar): ");
                    BigDecimal pMax = lerBigDecimalOpcional("Preço máximo (ENTER p/ ignorar): ");
                    TipoCapa capa = lerTipoCapaOpcional();
                    System.out.print("Apenas com estoque > 0? (S/N): ");
                    boolean est = scanner.nextLine().trim().equalsIgnoreCase("S");
                    livroDAO.buscarComFiltroDinamicoCriteria(tit, cat, pMin, pMax, capa, est)
                            .forEach(System.out::println);
                    break;
                case 12:
                    TipoCanal canal = lerTipoCanalOpcional();
                    FormaPagamento pag = lerFormaPagamentoOpcional();
                    System.out.print("UF do Cliente (ENTER p/ ignorar): ");
                    String uf = scanner.nextLine();
                    Date dIni = lerDataOpcional("Data inicial dd/MM/yyyy (ENTER p/ ignorar): ");
                    Date dFim = lerDataOpcional("Data final dd/MM/yyyy (ENTER p/ ignorar): ");
                    vendaDAO.buscarVendasComFiltroDinamicoCriteria(canal, pag, uf, dIni, dFim)
                            .forEach(System.out::println);
                    break;
                case 13:
                    System.out.print("Nome parcial do Cliente (ENTER p/ ignorar): ");
                    String nomeCli = scanner.nextLine();
                    System.out.print("Cidade (ENTER p/ ignorar): ");
                    String cidCli = scanner.nextLine();
                    System.out.print("UF (ENTER p/ ignorar): ");
                    String ufCli = scanner.nextLine();
                    System.out.print("Apenas clientes com compras realizadas? (S/N): ");
                    boolean comCompras = scanner.nextLine().trim().equalsIgnoreCase("S");
                    vendaDAO.buscarClientesComFiltroDinamicoCriteria(nomeCli, cidCli, ufCli, comCompras)
                            .forEach(System.out::println);
                    break;
            }
        }
    }

    private static void executarProcessoETL() {
        System.out.println("\n--- [EXECUÇÃO DO ETL INCREMENTAL: OLTP -> DATA WAREHOUSE] ---");
        System.out.println("[INTEGRAÇÃO]: Ponto de chamada pronto para ExecutorETL (Branch: feat/carga-oltp-e-etl).");
    }

    private static int lerInteiro(String mensagem) {
        while (true) {
            try {
                System.out.print(mensagem);
                return Integer.parseInt(scanner.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("[!] Digite um número inteiro válido.");
            }
        }
    }

    private static BigDecimal lerBigDecimal(String mensagem) {
        while (true) {
            try {
                System.out.print(mensagem);
                return new BigDecimal(scanner.nextLine().trim().replace(",", "."));
            } catch (NumberFormatException e) {
                System.out.println("[!] Digite um valor numérico válido (ex: 49.90).");
            }
        }
    }

    private static BigDecimal lerBigDecimalOpcional(String mensagem) {
        System.out.print(mensagem);
        String s = scanner.nextLine().trim().replace(",", ".");
        if (s.isEmpty()) return null;
        try { return new BigDecimal(s); } catch (NumberFormatException e) { return null; }
    }

    private static Date lerData(String mensagem) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
        while (true) {
            try {
                System.out.print(mensagem);
                return sdf.parse(scanner.nextLine().trim());
            } catch (ParseException e) {
                System.out.println("[!] Use o formato dd/MM/yyyy.");
            }
        }
    }

    private static Date lerDataOpcional(String mensagem) {
        System.out.print(mensagem);
        String s = scanner.nextLine().trim();
        if (s.isEmpty()) return null;
        try { return new SimpleDateFormat("dd/MM/yyyy").parse(s); } catch (ParseException e) { return null; }
    }

    private static TipoCapa lerTipoCapa() {
        System.out.println("Tipo de Capa: [1] DURA | [2] BROCHURA | [3] DIGITAL");
        int op = lerInteiro("Opção: ");
        return op == 1 ? TipoCapa.DURA : (op == 3 ? TipoCapa.DIGITAL : TipoCapa.BROCHURA);
    }

    private static TipoCapa lerTipoCapaOpcional() {
        System.out.print("Tipo de Capa ([1] DURA | [2] BROCHURA | [3] DIGITAL | ENTER p/ todos): ");
        String s = scanner.nextLine().trim();
        return "1".equals(s) ? TipoCapa.DURA : ("2".equals(s) ? TipoCapa.BROCHURA : ("3".equals(s) ? TipoCapa.DIGITAL : null));
    }

    private static TipoCanal lerTipoCanalOpcional() {
        System.out.print("Canal ([1] FISICA | [2] ONLINE | ENTER p/ todos): ");
        String s = scanner.nextLine().trim();
        return "1".equals(s) ? TipoCanal.FISICA : ("2".equals(s) ? TipoCanal.ONLINE : null);
    }

    private static FormaPagamento lerFormaPagamento() {
        System.out.println("Forma de Pagamento: [1] PIX | [2] CARTAO_CREDITO | [3] BOLETO | [4] DINHEIRO");
        int op = lerInteiro("Opção: ");
        switch (op) {
            case 2: return FormaPagamento.CARTAO_CREDITO;
            case 3: return FormaPagamento.BOLETO;
            case 4: return FormaPagamento.DINHEIRO;
            default: return FormaPagamento.PIX;
        }
    }

    private static FormaPagamento lerFormaPagamentoOpcional() {
        System.out.print("Pagamento ([1] PIX | [2] CARTAO_CREDITO | [3] BOLETO | [4] DINHEIRO | ENTER p/ todos): ");
        String s = scanner.nextLine().trim();
        switch (s) {
            case "1": return FormaPagamento.PIX;
            case "2": return FormaPagamento.CARTAO_CREDITO;
            case "3": return FormaPagamento.BOLETO;
            case "4": return FormaPagamento.DINHEIRO;
            default: return null;
        }
    }
}