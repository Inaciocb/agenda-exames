package br.com.desafio.agendaexames.comum.erro;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Converte toda falha em ProblemDetail (RFC 9457) com mensagem em português (constituição §6; plano 01, D2 a D4).
 *
 * Estende o ResponseEntityExceptionHandler, que já trata as exceções do próprio Spring MVC.
 * Os métodos sobrescritos abaixo só trocam as mensagens dele (em inglês) por mensagens em português.
 *
 * Convenção: o código da aplicação lança as exceções deste pacote, nunca ResponseStatusException.
 * Uma ResponseStatusException chegaria à rede de segurança 1 sem corpo e teria o motivo trocado
 * pela mensagem genérica.
 */
@RestControllerAdvice
public class TratadorDeErros extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratadorDeErros.class);

    private static final String TITULO_DADOS_INVALIDOS = "Dados inválidos";
    private static final String TITULO_NAO_ENCONTRADO = "Não encontrado";
    private static final String TITULO_CONFLITO = "Conflito";
    private static final String TITULO_REGRA_DE_NEGOCIO = "Regra de negócio";

    /**
     * Constraints do banco (V1) com mensagem própria; as outras recebem uma mensagem genérica (D4).
     * As duas de agendamento cobrem a corrida entre requisições simultâneas (plano 03, D5): sem horário,
     * porque a mensagem do banco não é usada.
     */
    private static final Map<String, String> MENSAGEM_POR_CONSTRAINT = Map.of(
            "uk_paciente_cpf", "Já existe paciente com este CPF",
            "uk_sala_nome", "Já existe sala com este nome",
            "ex_agendamento_sala", "A sala já tem um exame nesse horário",
            "ex_agendamento_paciente", "O paciente já tem um exame nesse horário");

    // ------------------------------------------------------------------ categorias da constituição (D2)

    @ExceptionHandler(DadosInvalidosException.class)
    public ProblemDetail dadosInvalidos(DadosInvalidosException ex) {
        return problema(HttpStatus.BAD_REQUEST, TITULO_DADOS_INVALIDOS, ex.getMessage());
    }

    @ExceptionHandler(NaoEncontradoException.class)
    public ProblemDetail naoEncontrado(NaoEncontradoException ex) {
        return problema(HttpStatus.NOT_FOUND, TITULO_NAO_ENCONTRADO, ex.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    public ProblemDetail conflito(ConflitoException ex) {
        return problema(HttpStatus.CONFLICT, TITULO_CONFLITO, ex.getMessage());
    }

    /** 422: os dados estão certos, mas a operação não é permitida (plano 01, D2; specs 03 e 04). */
    @ExceptionHandler(RegraDeNegocioException.class)
    public ProblemDetail regraDeNegocio(RegraDeNegocioException ex) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, TITULO_REGRA_DE_NEGOCIO, ex.getMessage());
    }

    // ------------------------------------------------------------------ constraints do banco (D4)

    /**
     * O banco recusou a gravação. Acontece, por exemplo, quando duas requisições com o mesmo CPF
     * passam juntas pela consulta do service. O detail é sempre um texto fixo: a mensagem do
     * PostgreSQL pode trazer o valor gravado (o CPF, por exemplo) e nunca vai para o cliente.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail violacaoDeIntegridade(DataIntegrityViolationException ex) {
        String constraint = NomeDaConstraint.de(ex);
        if (constraint != null && MENSAGEM_POR_CONSTRAINT.containsKey(constraint)) {
            return problema(HttpStatus.CONFLICT, TITULO_CONFLITO, MENSAGEM_POR_CONSTRAINT.get(constraint));
        }
        if (constraint != null && constraint.startsWith("ck_")) {
            return problema(HttpStatus.BAD_REQUEST, TITULO_DADOS_INVALIDOS,
                    "Os dados enviados violam uma regra de validação.");
        }
        // Caso genérico: pode ser conflito legítimo ou defeito da aplicação (ex.: NOT NULL que a validação
        // deveria ter pego). Fica um rastro no log, só com o nome da constraint, nunca com os valores.
        log.warn("Violação de integridade sem mensagem própria: constraint {}", constraint);
        return problema(HttpStatus.CONFLICT, TITULO_CONFLITO, "A operação conflita com dados já existentes.");
    }

    /**
     * Corrida que termina em deadlock (40P01) em vez de violação de exclusão (23P01): nas constraints EXCLUDE,
     * duas transações simultâneas podem inserir antes de conferir e esperar uma pela outra. O PostgreSQL aborta
     * uma delas. É o mesmo conflito do AG-12 visto por outro caminho, e erro do cliente nunca vira 500 (plano 03, D5).
     */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ProblemDetail travaNoBanco(PessimisticLockingFailureException ex) {
        log.warn("Gravação abortada pelo banco por disputa de trava: {}", ex.getClass().getSimpleName());
        return problema(HttpStatus.CONFLICT, TITULO_CONFLITO,
                "Outra operação disputou os mesmos dados ao mesmo tempo. Tente de novo.");
    }

    /**
     * Trava otimista (MD-06; plano 04, D4): outra requisição alterou o mesmo registro entre a leitura e a gravação.
     * A segunda alteração é recusada em vez de sobrescrever a primeira sem aviso.
     * Premissa da mensagem: só o Agendamento tem @Version. Se outra entidade ganhar, a mensagem precisa mudar.
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail alteracaoSimultanea(OptimisticLockingFailureException ex) {
        return problema(HttpStatus.CONFLICT, TITULO_CONFLITO,
                "O agendamento foi alterado por outra requisição ao mesmo tempo. Consulte e tente de novo.");
    }

    // ------------------------------------------------------------------ erro inesperado (rede de segurança 2)

    /** Só para defeito da aplicação: o detalhe vai para o log, nunca para a resposta. */
    @ExceptionHandler(Exception.class)
    public ProblemDetail inesperado(Exception ex) {
        log.error("Erro inesperado ao processar a requisição", ex);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Erro interno inesperado.");
    }

    // ------------------------------------------------------------------ erros do Spring MVC, em português (D3)

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<CampoInvalido> campos = ex.getBindingResult().getFieldErrors().stream()
                .map(erro -> new CampoInvalido(erro.getField(), erro.getDefaultMessage()))
                .toList();
        ProblemDetail corpo = problema(status, TITULO_DADOS_INVALIDOS, "Um ou mais campos são inválidos.");
        corpo.setProperty("campos", campos);
        return handleExceptionInternal(ex, corpo, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "O corpo da requisição está malformado ou ilegível.";
        // Valor inválido num campo de um JSON bem formado (texto no lugar de número, data inválida, número
        // fora do limite do int): diz qual campo. JsonMappingException cobre MismatchedInputException e o
        // "out of range" embrulhado pelo Jackson. JSON malformado (JsonParseException) não é JsonMappingException
        // e fica com a mensagem genérica.
        if (ex.getCause() instanceof JsonMappingException erro && !erro.getPath().isEmpty()) {
            detalhe = "Valor inválido para o campo " + caminho(erro.getPath()) + "." + valoresAceitos(erro);
        }
        return handleExceptionInternal(ex, problema(status, TITULO_DADOS_INVALIDOS, detalhe), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "Valor inválido para o parâmetro " + ex.getPropertyName() + "." + valoresAceitos(ex.getRequiredType());
        return handleExceptionInternal(ex, problema(status, TITULO_DADOS_INVALIDOS, detalhe), headers, status, request);
    }

    /** Parâmetro obrigatório ausente, como a data da agenda (AGD-11; plano 05, D6). */
    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "O parâmetro " + ex.getParameterName() + " é obrigatório.";
        return handleExceptionInternal(ex, problema(status, TITULO_DADOS_INVALIDOS, detalhe), headers, status, request);
    }

    /**
     * Limites de parâmetros da rota (@Min/@Max em @RequestParam, como page e size da agenda: AGD-08; plano 05, D6).
     * Sai com "campos", no mesmo formato da validação do corpo. O nome em "campos" é o do parâmetro Java, igual
     * ao do HTTP enquanto os @RequestParam não renomearem o parâmetro (hoje nenhum renomeia).
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<CampoInvalido> campos = ex.getParameterValidationResults().stream()
                .flatMap(resultado -> resultado.getResolvableErrors().stream()
                        .map(erro -> new CampoInvalido(resultado.getMethodParameter().getParameterName(),
                                erro.getDefaultMessage())))
                .toList();
        if (status.is5xxServerError()) {
            // Falha na validação do valor de retorno: defeito da aplicação, não do cliente (rede de segurança 1).
            return handleExceptionInternal(ex, null, headers, status, request);
        }
        ProblemDetail corpo = problema(status, TITULO_DADOS_INVALIDOS, "Um ou mais parâmetros são inválidos.");
        corpo.setProperty("campos", campos);
        return handleExceptionInternal(ex, corpo, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "O método " + ex.getMethod() + " não é suportado nesta rota.";
        return handleExceptionInternal(ex, problema(status, "Método não permitido", detalhe), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail corpo = problema(status, "Tipo de conteúdo não suportado",
                "O tipo de conteúdo enviado não é suportado. Use application/json.");
        return handleExceptionInternal(ex, corpo, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex, problema(status, TITULO_NAO_ENCONTRADO, "Rota não encontrada."),
                headers, status, request);
    }

    /**
     * Rede de segurança 1. Todo erro do Spring MVC termina aqui.
     * - Se o corpo já veio montado (pelas sobrescritas acima), ele é mantido.
     * - Se veio vazio (body == null), é um erro do Spring sem sobrescrita própria, que sairia com a
     *   mensagem padrão em inglês. O status do Spring é mantido; título e detalhe viram genéricos, em português.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (body != null) {
            return super.handleExceptionInternal(ex, body, headers, status, request);
        }
        ProblemDetail corpo;
        if (status.is5xxServerError()) {
            // 5xx é defeito da aplicação, como na rede de segurança 2: vai para o log.
            log.error("Erro interno do Spring MVC ao processar a requisição", ex);
            corpo = problema(status, "Erro interno", "Erro interno inesperado.");
        } else {
            String titulo = status.value() == 400 ? TITULO_DADOS_INVALIDOS : "Requisição não atendida";
            corpo = problema(status, titulo, "A requisição não pôde ser processada.");
        }
        return super.handleExceptionInternal(ex, corpo, headers, status, request);
    }

    // ------------------------------------------------------------------ apoio

    private static ProblemDetail problema(HttpStatusCode status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }

    /** " Valores aceitos: A, B." quando o campo é um enum (ST-12; plano 04, D5); vazio nos outros casos. */
    private static String valoresAceitos(JsonMappingException erro) {
        return erro instanceof InvalidFormatException formato ? valoresAceitos(formato.getTargetType()) : "";
    }

    /** O mesmo, a partir do tipo esperado: também serve para parâmetros da rota (AGD-11; plano 05, D6). */
    private static String valoresAceitos(Class<?> tipo) {
        if (tipo != null && tipo.isEnum()) {
            return Arrays.stream(tipo.getEnumConstants())
                    .map(constante -> ((Enum<?>) constante).name())
                    .collect(Collectors.joining(", ", " Valores aceitos: ", "."));
        }
        return "";
    }

    /** Caminho do campo no JSON, por exemplo "numero" ou "paciente.nome". */
    private static String caminho(List<JsonMappingException.Reference> referencias) {
        return referencias.stream()
                .map(r -> r.getFieldName() != null ? r.getFieldName() : "[" + r.getIndex() + "]")
                .collect(Collectors.joining("."));
    }
}
