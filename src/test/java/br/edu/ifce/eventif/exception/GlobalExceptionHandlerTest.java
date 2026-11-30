package br.edu.ifce.eventif.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void deveRetornarView403ParaAccessDenied() {
        assertThat(handler.handleAccessDenied()).isEqualTo("error/403");
    }

    @Test
    void deveRetornarViewNegocioComMensagemAmigavelParaBusinessException() {
        Model model = new ConcurrentModel();
        String view = handler.handleBusinessException(new BusinessException("Regra violada."), model);

        assertThat(view).isEqualTo("error/negocio");
        assertThat(model.getAttribute("erro")).isEqualTo("Regra violada.");
    }

    @Test
    void deveRetornarView404ParaResponseStatusNotFound() {
        ModelAndView mav = handler.handleResponseStatusException(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Não encontrado"));

        assertThat(mav.getViewName()).isEqualTo("error/404");
        assertThat(mav.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
