package br.com.zyra.dto;

// contadores do painel do admin (GET /painel)
// realizacoesPendentes: esperando avaliação
// usuariosAtivos: contas de usuário (sem admins) com estado ATIVO
// resgatesMes: resgates CONCLUIDOS no mês atual (horário de São Paulo)
// contatosSemana: mensagens de contato recebidas nesta semana, de segunda a domingo (horário de São Paulo)
public record PainelSaidaDTO(
        long realizacoesPendentes,
        long usuariosAtivos,
        long resgatesMes,
        long contatosSemana
) {
}
