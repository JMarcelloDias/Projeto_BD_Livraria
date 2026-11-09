package br.edu.ucsal.livraria.view;

import java.math.BigDecimal;
import java.util.List;
import java.util.Scanner;

import br.edu.ucsal.livraria.dao.GenericDAO;
import br.edu.ucsal.livraria.model.Cliente;
import br.edu.ucsal.livraria.model.Endereco;
import br.edu.ucsal.livraria.model.Livro;
import br.edu.ucsal.livraria.util.JPAUtil;

public class MenuConsole {

    private static final Scanner scanner = new Scanner(System.in);
    private static final GenericDAO<Livro, Long> livroDAO = new GenericDAO<>(Livro.class);
    private static final GenericDAO<Cliente, Long> clienteDAO = new GenericDAO<>(Cliente.class);

    public static void main(String[] args) {
        System.out.println("Inicializando conexão com o Banco de Dados via JPA/Hibernate...");
        // Valida a conexão logo quando abre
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
        System.out.println(" [5] Executar Consultas Analíticas OLTP ");
        System.out.println(" [6] Executar ETL Incremental");
        System.out.println(" [0] Sair");
        System.out.println("==============================================================");
    }

    // =========================================================================
    // SUBMENU 1: CRUD DE LIVRO
    // =========================================================================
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

                    Livro novoLivro = new Livro(isbn, titulo, editora, preco, estoque);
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

    // =========================================================================
    // SUBMENU 2: CRUD DE CLIENTE
    // =========================================================================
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

    // =========================================================================
    // PONTOS DE INTEGRAÇÃO 
    // =========================================================================

    private static void registrarVendaAoVivo() {
        System.out.println("\n--- [REGISTRAR NOVA VENDA AO VIVO] ---");
        // Quando o Desenvolvedor ORM entregar a classe Venda e ItemVenda,
        // basta instanciar Venda aqui pegando o ID do Cliente e ID do Livro!
        System.out.println("[INTEGRAÇÃO]: Aguardando merge das entidades Venda, ItemVenda e Loja (Branch: feat/entidades-e-consultas-orm).");
    }

    private static void executarCargaInicialOLTP() {
        System.out.println("\n--- [CARGA MASSIVA DE DADOS OLTP] ---");
        System.out.println("Gerando no mínimo 200 clientes, 100 livros, 5 lojas (físicas e online) e 2.000 vendas...");
        // Aqui você chamará: new CargaDadosService().popularBanco();
        System.out.println("[INTEGRAÇÃO]: Ponto de chamada pronto para CargaDadosService (Branch: feat/carga-oltp-e-etl).");
    }

    private static void menuConsultasJpqlCriteria() {
        System.out.println("\n--- [CONSULTAS ANALÍTICAS OLTP: 10 JPQL + 3 CRITERIA] ---");
        System.out.println("1. [JPQL] Total de vendas por cliente com HAVING (NamedQuery)");
        System.out.println("2. [JPQL] Vendas com itens carregados via JOIN FETCH (Evita problema N+1)");
        System.out.println("3. [Criteria API] Busca dinâmica de livros por faixa de preço, categoria e canal");
        // Aqui você chamará os métodos do VendaDAO / LivroDAO criados pelo Desenvolvedor ORM
        System.out.println("[INTEGRAÇÃO]: Ponto de chamada pronto para os DAOs específicos (Branch: feat/entidades-e-consultas-orm).");
    }

    private static void executarProcessoETL() {
        System.out.println("\n--- [EXECUÇÃO DO ETL INCREMENTAL: OLTP -> DATA WAREHOUSE] ---");
        System.out.println("1. Extraindo novos registros de 'livraria_oltp' para área de Staging...");
        System.out.println("2. Padronizando textos, tratando nulos e verificando SCD Tipo 2 em dim_cliente...");
        System.out.println("3. Carregando fatos e dimensões em 'livraria_dw' e contabilizando linhas antes/depois...");
        // Aqui você chamará: new ExecutorETL().executarCargaIncremental();
        System.out.println("[INTEGRAÇÃO]: Ponto de chamada pronto para ExecutorETL (Branch: feat/carga-oltp-e-etl).");
    }

    // =========================================================================
    // MÉTODOS AUXILIARES DE LEITURA NO CONSOLE
    // =========================================================================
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
                String entrada = scanner.nextLine().trim().replace(",", ".");
                return new BigDecimal(entrada);
            } catch (NumberFormatException e) {
                System.out.println("[!] Digite um valor numérico válido (ex: 49.90).");
            }
        }
    }
}