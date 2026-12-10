import re
import unicodedata

_ASPAS = str.maketrans({"“": '"', "”": '"', "‘": "'", "’": "'", "«": '"', "»": '"', "–": "-", "—": "-"})
_ESPACOS = re.compile(r"\s+")
_NUMERO = re.compile(r"\d+(?:[.,]\d+)?")


def normalizar(texto: str) -> str:
    """Para comparar trechos: sem diferença de maiúscula, aspas, travessão ou espaços."""
    texto = unicodedata.normalize("NFC", texto).translate(_ASPAS).casefold()
    return _ESPACOS.sub(" ", texto).strip()


def numeros(texto: str) -> set[str]:
    """Números escritos no texto, com vírgula ou ponto decimal tratados igual ("1,5" == "1.5")."""
    return {n.replace(",", ".") for n in _NUMERO.findall(texto)}
