package com.fintech.credito.cliente.dto;
import com.fintech.credito.model.TipoPolitica;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record ClientePropostaRequest(
    @NotBlank @Size(max=100) String nome,
    @NotBlank @Pattern(regexp="\\d{11}") String cpf,
    @NotNull @Min(value=18, message="A idade mínima para cadastrar proposta neste motor é 18 anos completos.") @Max(value=100, message="A idade deve ser no maximo 100 anos.") Integer idade,
    @NotNull @DecimalMin("0.01") @Digits(integer=12, fraction=2) BigDecimal rendaMensal,
    @NotNull @DecimalMin("0.01") @Digits(integer=12, fraction=2) BigDecimal valorSolicitado,
    @NotNull @Min(1) @Max(120) Integer parcelas,
    @NotNull @Schema(description="Modalidade escolhida pelo cliente; define a politica aplicada na avaliacao.",example="CONSIGNADO_CLT") TipoPolitica politica) {}
