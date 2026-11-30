import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useNavigate } from 'react-router'
import { ErroApi } from '../../services/api'
import { atualizarMissao, cadastrarMissao } from '../../services/missaoService'
import type { FrequenciaMissao, MissaoEntradaDTO, MissaoSaidaDTO, ValidacaoMissao } from '../../types/missao'
import type { AvisoNavegacao } from '../../types/navegacao'
import {
  DESCRICAO_FREQUENCIA,
  DESCRICAO_VALIDACAO,
  ROTULO_FREQUENCIA,
  ROTULO_VALIDACAO,
} from '../../utils/rotulosMissao'
import CampoOpcoes, { type OpcaoCampo } from '../CampoOpcoes'
import CampoTexto from '../CampoTexto'
import CampoTextarea from '../CampoTextarea'
import MensagemRetorno from '../MensagemRetorno'

// no cadastro não existe missão ainda; na edição a página já buscou e passa a missão pronta
type FormularioMissaoProps = { modo: 'cadastro' } | { modo: 'edicao'; missao: MissaoSaidaDTO }

interface ValoresFormulario {
  nomeMissao: string
  requisito: string
  validacao: ValidacaoMissao
  frequencia: FrequenciaMissao
  // só usado no cadastro
  pontos: number
}

// mesmos padrões de MissaoBO.VALIDACAO_PADRAO / FREQUENCIA_PADRAO no backend
const VALIDACAO_PADRAO: ValidacaoMissao = 'MANUAL'
const FREQUENCIA_PADRAO: FrequenciaMissao = 'UNICA'

const OPCOES_VALIDACAO: OpcaoCampo[] = (['AUTOMATICA', 'MANUAL'] as const).map((valor) => ({
  valor,
  rotulo: ROTULO_VALIDACAO[valor],
  descricao: DESCRICAO_VALIDACAO[valor],
}))

const OPCOES_FREQUENCIA: OpcaoCampo[] = (['UNICA', 'DIARIA', 'SEMANAL'] as const).map((valor) => ({
  valor,
  rotulo: ROTULO_FREQUENCIA[valor],
  descricao: DESCRICAO_FREQUENCIA[valor],
}))

// mesmo valor de MissaoBO.PONTOS_PADRAO no backend
const PONTOS_PADRAO = 20

// mesmos limites e mesma mensagem de MissaoBO.PONTOS_MINIMO / PONTOS_MAXIMO no backend
const PONTOS_MINIMO = 1
const PONTOS_MAXIMO = 500
const MENSAGEM_PONTOS = `Os pontos da conquista devem estar entre ${PONTOS_MINIMO} e ${PONTOS_MAXIMO}.`

// remove espaços nas pontas antes de validar e de enviar (o backend grava sem eles)
const removerEspacos = (valor: string) => valor.trim()

function FormularioMissao(props: FormularioMissaoProps) {
  const navigate = useNavigate()
  // erro devolvido pela API no último envio (fica acima do formulário)
  const [erroApi, setErroApi] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ValoresFormulario>({
    // na edição a missão já chegou antes do formulário montar, então os valores entram direto
    defaultValues:
      props.modo === 'edicao'
        ? {
            nomeMissao: props.missao.nomeMissao,
            requisito: props.missao.requisito,
            validacao: props.missao.validacao,
            frequencia: props.missao.frequencia,
            pontos: PONTOS_PADRAO,
          }
        : {
            nomeMissao: '',
            requisito: '',
            validacao: VALIDACAO_PADRAO,
            frequencia: FREQUENCIA_PADRAO,
            pontos: PONTOS_PADRAO,
          },
  })

  // só é chamado se todos os campos passarem na validação;
  // enquanto a Promise não termina, isSubmitting fica true e o botão fica desabilitado
  async function enviar(valores: ValoresFormulario) {
    // limpa o erro do envio anterior antes de tentar de novo
    setErroApi(null)

    const dados: MissaoEntradaDTO = {
      nomeMissao: valores.nomeMissao,
      requisito: valores.requisito,
      validacao: valores.validacao,
      frequencia: valores.frequencia,
    }

    let aviso: AvisoNavegacao
    try {
      if (props.modo === 'cadastro') {
        const criada = await cadastrarMissao(dados, valores.pontos)
        aviso = { mensagem: `Missão "${criada.nomeMissao}" cadastrada com sucesso!`, tipo: 'sucesso' }
      } else {
        const atualizada = await atualizarMissao(props.missao.id, dados)
        aviso = { mensagem: `Missão "${atualizada.nomeMissao}" atualizada com sucesso!`, tipo: 'sucesso' }
      }
    } catch (e) {
      setErroApi(e instanceof ErroApi ? e.message : 'Não foi possível salvar a missão. Tente novamente.')
      return
    }

    // a lista do admin lê o aviso do location.state e mostra a mensagem no topo
    navigate('/admin/missoes', { state: aviso })
  }

  return (
    <>
      {erroApi && <MensagemRetorno tipo="erro" texto={erroApi} />}

      {/* noValidate: a validação é do React Hook Form, não a do navegador */}
      <form
        noValidate
        onSubmit={handleSubmit(enviar)}
        className="mx-auto flex max-w-[76rem] flex-col gap-[2.4rem] mobile-lg:gap-[2.8rem] tablet:gap-[3.2rem]"
      >
        {/* limites iguais aos do MissaoEntradaDTO (backend); mensagens no estilo do projeto original */}
        <CampoTexto
          id="missao-nome"
          label="Nome da missão"
          placeholder="Ex.: Use o transporte público hoje"
          register={register('nomeMissao', {
            setValueAs: removerEspacos,
            required: 'Informe o nome da missão.',
            minLength: { value: 3, message: 'Use pelo menos 3 caracteres.' },
            maxLength: { value: 100, message: 'Use no máximo 100 caracteres.' },
          })}
          erro={errors.nomeMissao?.message}
        />

        <CampoTextarea
          id="missao-requisito"
          label="Requisito"
          placeholder="Descreva o que o usuário precisa fazer para completar a missão"
          rows={4}
          register={register('requisito', {
            setValueAs: removerEspacos,
            required: 'Informe o requisito da missão.',
            minLength: { value: 3, message: 'Use pelo menos 3 caracteres.' },
            maxLength: { value: 255, message: 'Use no máximo 255 caracteres.' },
          })}
          erro={errors.requisito?.message}
        />

        <CampoOpcoes
          id="missao-validacao"
          legenda="Como a missão é validada"
          opcoes={OPCOES_VALIDACAO}
          register={register('validacao', { required: 'Escolha como a missão é validada.' })}
          erro={errors.validacao?.message}
        />

        <CampoOpcoes
          id="missao-frequencia"
          legenda="Quantas vezes pode ser realizada"
          opcoes={OPCOES_FREQUENCIA}
          register={register('frequencia', { required: 'Escolha a frequência da missão.' })}
          erro={errors.frequencia?.message}
        />

        {/* pontos só no cadastro: a edição não mexe na conquista */}
        {props.modo === 'cadastro' && (
          <CampoTexto
            id="missao-pontos"
            label="Pontos de recompensa"
            type="number"
            placeholder="20"
            register={register('pontos', {
              // converte para number; campo vazio vira NaN e cai no required/validate
              valueAsNumber: true,
              required: 'Informe os pontos de recompensa.',
              min: { value: PONTOS_MINIMO, message: MENSAGEM_PONTOS },
              max: { value: PONTOS_MAXIMO, message: MENSAGEM_PONTOS },
              validate: (valor) => Number.isInteger(valor) || 'Use um número inteiro.',
            })}
            erro={errors.pontos?.message}
          />
        )}

        <hr className="h-[1.5px] border-none bg-separator-light" aria-hidden="true" />

        <button
          type="submit"
          disabled={isSubmitting}
          className="block w-full rounded-controle bg-card-green px-[2.4rem] py-[1.3rem] text-center font-texto text-[1.5rem] font-semibold text-title shadow-botao-verde transition-[background-color,transform,box-shadow] duration-300 hover:scale-[1.02] hover:bg-card-dark-green hover:text-text-light-yellow hover:shadow-botao-verde-hover active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-70 mobile-lg:px-[3rem] mobile-lg:py-[1.4rem] mobile-lg:text-[1.6rem] tablet:px-[3.6rem] tablet:py-[1.5rem]"
        >
          {isSubmitting ? 'Salvando...' : props.modo === 'cadastro' ? 'Cadastrar missão' : 'Salvar alterações'}
        </button>
      </form>
    </>
  )
}

export default FormularioMissao
