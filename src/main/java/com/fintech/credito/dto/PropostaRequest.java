package com.fintech.credito.dto;
import com.fintech.credito.model.TipoPolitica;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record PropostaRequest(
    @NotBlank @Size(max=100) @Schema(example="Pessoa Sintetica da Semana 1") String nome,
    @NotBlank @Pattern(regexp="\\d{11}") @Schema(description="Identificador ficticio de 11 digitos; nunca enviar CPF real",example="00000000000") String cpf,
    @NotNull @Min(value=18, message="A idade mínima para cadastrar proposta neste motor é 18 anos completos.") @Max(value=100, message="A idade deve ser no maximo 100 anos.") @Schema(description="Idade minima 18; regra de elegibilidade do motor.",example="30") Integer idade,
    @NotNull @DecimalMin("0.01") @Digits(integer=12,fraction=2) @Schema(example="5000.00") BigDecimal rendaMensal,
    @NotNull @DecimalMin("0.01") @Digits(integer=12,fraction=2) @Schema(example="12000.00") BigDecimal valorSolicitado,
    @NotNull @Min(1) @Max(120) @Schema(example="12") Integer parcelas,
    @NotNull @Schema(description="CONSIGNADO_CLT e CONSIGNADO_SERVIDOR_FEDERAL sao referencias de margem consignada; CONSERVADORA e FLEXIVEL sao cenarios didaticos.",example="CONSIGNADO_CLT") TipoPolitica politica
) {}
