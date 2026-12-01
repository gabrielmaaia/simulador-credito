package com.fintech.credito.exception;
import java.time.Instant;
import java.util.List;
public record ApiError(Instant timestamp,int status,String codigo,String mensagem,String caminho,List<String> detalhes) {}
