package com.janderson.borajuntos.model

import android.util.Patterns

fun validarAutenticacao(nome: String,email: String,senha: String,confirmacao: String?,cadastro: Boolean): String? = when {
 cadastro && nome.trim().length !in 2..80 -> "Informe um nome entre 2 e 80 caracteres."
 email.trim().length > 254 || !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Informe um e-mail válido."
 senha.isEmpty() -> "Informe sua senha."
 cadastro && senha.length < 6 -> "Use pelo menos 6 caracteres na senha."
 cadastro && senha != confirmacao -> "As senhas não coincidem."
 else -> null
}
