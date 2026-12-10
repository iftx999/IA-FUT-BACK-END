"""Base dos modelos da API: JSON em camelCase (o back-end é Java) e campo desconhecido é erro."""

from pydantic import BaseModel, ConfigDict
from pydantic.alias_generators import to_camel


class ModeloDaApi(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, extra="forbid")


class ModeloDoLlm(BaseModel):
    """Saída pedida ao LLM: o esquema vira o formato estruturado da chamada. Campo a mais é erro."""

    model_config = ConfigDict(extra="forbid")


class Metadados(ModeloDaApi):
    modelo: str
    versao_prompt: str
    tentativas: int
