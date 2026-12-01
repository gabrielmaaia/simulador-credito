"""Captura as telas reais da v0.4.0 para o deck de apresentacao.

Requer a aplicacao em execucao em http://localhost:8080 e o Chromium do sistema.
Uso: python3 scripts/capturar-telas.py
"""
import json
import pathlib
import time
import urllib.request

from playwright.sync_api import sync_playwright

BASE = "http://localhost:8080"
DEST = pathlib.Path("evidencias/v0.4.0")
DEST.mkdir(parents=True, exist_ok=True)
SUFIXO = int(time.time())
EMAIL = f"cliente.tela.{SUFIXO}@example.test"
SENHA = "SenhaSegura123"


def api(path, method="GET", body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req) as resp:
        return json.loads(resp.read().decode())


api("/auth/registrar", "POST", {"nome": "Marina Alves", "email": EMAIL, "senha": SENHA})
analista = api("/auth/login", "POST", {"email": "analista@motor.local", "senha": "Analista123!"})["accessToken"]

with sync_playwright() as p:
    browser = p.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
    page = browser.new_page(viewport={"width": 1440, "height": 960}, device_scale_factor=2)
    page.goto(BASE + "/cliente.html", wait_until="networkidle")
    page.evaluate("document.getElementById('login-feedback').hidden = true")
    page.locator("#auth-area").screenshot(path=str(DEST / "tela-login-cliente.png"))

    page.fill("#login-email", EMAIL)
    page.fill("#login-password", SENHA)
    page.click("#login-form button[type=submit]")
    page.wait_for_selector("#client-area:not([hidden])", timeout=10000)

    propostas = [
        {"nome": "Marina Alves", "cpf": "00000000000", "idade": 34,
         "rendaMensal": 6500.00, "valorSolicitado": 15600.00, "parcelas": 12},
        {"nome": "Marina Alves", "cpf": "00000000000", "idade": 34,
         "rendaMensal": 2400.00, "valorSolicitado": 4800.00, "parcelas": 2},
    ]
    for proposta in propostas:
        page.fill("#proposal-name", proposta["nome"])
        page.fill("#proposal-cpf", proposta["cpf"])
        page.fill("#proposal-age", str(proposta["idade"]))
        page.fill("#proposal-income", str(proposta["rendaMensal"]))
        page.fill("#proposal-amount", str(proposta["valorSolicitado"]))
        page.fill("#proposal-installments", str(proposta["parcelas"]))
        page.click("#proposal-form button[type=submit]")
        page.wait_for_timeout(700)

    token_cliente = page.evaluate("sessionStorage.getItem('motorCredito.clientToken')")
    lista = api("/cliente/propostas", token=token_cliente)
    for item in lista:
        api(f"/propostas/{item['id']}/avaliacoes", "POST", token=analista)

    page.click("#refresh-button")
    page.wait_for_timeout(900)
    painel = page.locator(".client-grid article.panel").nth(1)
    painel.screenshot(path=str(DEST / "tela-propostas-cliente.png"))
    cartoes = page.locator("#proposal-list article.proposal-card")
    cartoes.nth(0).screenshot(path=str(DEST / "card-recusada.png"))
    cartoes.nth(1).screenshot(path=str(DEST / "card-aprovada.png"))

    aceitar = page.locator("#proposal-list button", has_text="Aceitar proposta").first
    aceitar.click()
    page.wait_for_timeout(1200)
    painel.screenshot(path=str(DEST / "tela-aceite-cliente.png"))
    page.locator("#proposal-list article.proposal-card").nth(1).screenshot(
        path=str(DEST / "card-aceita.png"))

    page.goto(BASE + "/", wait_until="networkidle")
    page.wait_for_timeout(500)
    page.screenshot(path=str(DEST / "tela-login-analista.png"))
    browser.close()

print("Capturas salvas em", DEST.resolve())
