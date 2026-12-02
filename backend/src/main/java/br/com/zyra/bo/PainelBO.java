package br.com.zyra.bo;

import br.com.zyra.dao.ContatoDAO;
import br.com.zyra.dao.RealizacaoDAO;
import br.com.zyra.dao.ResgateDAO;
import br.com.zyra.dao.UsuarioDAO;
import br.com.zyra.dto.PainelSaidaDTO;
import br.com.zyra.model.Perfil;
import br.com.zyra.model.StatusConta;
import br.com.zyra.model.StatusRealizacao;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;

// contadores do painel do admin (só leitura)
// "este mês" e "esta semana" seguem o horário de São Paulo (como as missões): o BO calcula o início
// e o fim do período, converte para UTC (como as datas são gravadas) e o DAO conta no intervalo [início, fim)
@Service
public class PainelBO {

    private static final ZoneId FUSO_SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    private final RealizacaoDAO realizacaoDAO;
    private final UsuarioDAO usuarioDAO;
    private final ResgateDAO resgateDAO;
    private final ContatoDAO contatoDAO;

    public PainelBO(RealizacaoDAO realizacaoDAO, UsuarioDAO usuarioDAO, ResgateDAO resgateDAO, ContatoDAO contatoDAO) {
        this.realizacaoDAO = realizacaoDAO;
        this.usuarioDAO = usuarioDAO;
        this.resgateDAO = resgateDAO;
        this.contatoDAO = contatoDAO;
    }

    public PainelSaidaDTO buscarContadores() {
        LocalDate hoje = LocalDate.now(FUSO_SAO_PAULO);
        LocalDate inicioMes = hoje.withDayOfMonth(1);
        LocalDate segunda = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        return new PainelSaidaDTO(
                realizacaoDAO.contarPorStatus(StatusRealizacao.PENDENTE),
                usuarioDAO.contarPorPerfilEStatus(Perfil.USUARIO, StatusConta.ATIVO),
                resgateDAO.contarConcluidosNoPeriodo(inicioDoDia(inicioMes), inicioDoDia(inicioMes.plusMonths(1))),
                contatoDAO.contarNoPeriodo(inicioDoDia(segunda), inicioDoDia(segunda.plusWeeks(1))));
    }

    // meia-noite do dia em São Paulo, convertida para UTC (como as datas são gravadas)
    private LocalDateTime inicioDoDia(LocalDate dia) {
        return LocalDateTime.ofInstant(dia.atStartOfDay(FUSO_SAO_PAULO).toInstant(), ZoneOffset.UTC);
    }
}
