import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { ErroApi } from '../../services/api'
import { alterarSenhaConta } from '../../services/contaService'
import BlocoPerfil from '../BlocoPerfil'
import CampoTexto from '../CampoTexto'
import MensagemRetorno from '../MensagemRetorno'

// campos da tela; a confirmação fica só aqui e não vai para a API
interface ValoresSenha {
  senhaAtual: string
  novaSenha: string
  confirmacaoSenha: string
}

const VALORES_INICIAIS: ValoresSenha = { senhaAtual: '', novaSenha: '', confirmacaoSenha: '' }

// bloco "Trocar senha": exige a senha atual (quem encontrar a sessão aberta não consegue trocar)
function FormularioSenha() {
  const [retorno, setRetorno] = useState<{ tipo: 'sucesso' | 'erro'; texto: string } | null>(null)

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<ValoresSenha>({ defaultValues: VALORES_INICIAIS })

  async function enviar({ senhaAtual, novaSenha }: ValoresSenha) {
    setRetorno(null)
    try {
      await alterarSenhaConta({ senhaAtual, novaSenha })
      // limpa os campos: senha não fica preenchida na tela depois de salvar
      reset(VALORES_INICIAIS)
      setRetorno({ tipo: 'sucesso', texto: 'Senha alterada com sucesso!' })
    } catch (e) {
      setRetorno({
        tipo: 'erro',
        texto: e instanceof ErroApi ? e.message : 'Não foi possível alterar a senha. Tente novamente.',
      })
    }
  }

  return (
    <BlocoPerfil titulo="Trocar senha">
      {retorno && <MensagemRetorno tipo={retorno.tipo} texto={retorno.texto} />}

      <form noValidate onSubmit={handleSubmit(enviar)} className="flex flex-col gap-[2rem]">
        {/* limites iguais aos do SenhaEntradaDTO (backend) */}
        <CampoTexto
          id="senha-atual"
          label="Senha atual"
          type="password"
          autoComplete="current-password"
          register={register('senhaAtual', { required: 'Informe a senha atual.' })}
          erro={errors.senhaAtual?.message}
        />

        <CampoTexto
          id="senha-nova"
          label="Nova senha (de 8 a 72 caracteres)"
          type="password"
          autoComplete="new-password"
          register={register('novaSenha', {
            required: 'Informe a nova senha.',
            minLength: { value: 8, message: 'A nova senha deve ter entre 8 e 72 caracteres.' },
            maxLength: { value: 72, message: 'A nova senha deve ter entre 8 e 72 caracteres.' },
          })}
          erro={errors.novaSenha?.message}
        />

        <CampoTexto
          id="senha-confirmacao"
          label="Confirme a nova senha"
          type="password"
          autoComplete="new-password"
          register={register('confirmacaoSenha', {
            required: 'Confirme a nova senha.',
            validate: (valor, valores) => valor === valores.novaSenha || 'As senhas não conferem.',
          })}
          erro={errors.confirmacaoSenha?.message}
        />

        <button type="submit" disabled={isSubmitting} className="block w-full rounded-controle bg-card-green px-[2.4rem] py-[1.3rem] text-center font-texto text-[1.5rem] font-semibold text-title shadow-botao-verde transition-[background-color,transform,box-shadow] duration-300 hover:scale-[1.02] hover:bg-card-dark-green hover:text-text-light-yellow hover:shadow-botao-verde-hover active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-70 mobile-lg:text-[1.6rem]">
          {isSubmitting ? 'Salvando...' : 'Trocar senha'}
        </button>
      </form>
    </BlocoPerfil>
  )
}

export default FormularioSenha
