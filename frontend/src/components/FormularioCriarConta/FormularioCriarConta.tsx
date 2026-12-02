import { useState } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { Link } from 'react-router'
import { useSessao } from '../../hooks/useSessao'
import { ErroApi } from '../../services/api'
import { cadastrarUsuario } from '../../services/usuarioService'
import CampoCaptcha from '../CampoCaptcha'
import CampoTexto from '../CampoTexto'
import EntrarComGoogle from '../EntrarComGoogle'
import MensagemRetorno from '../MensagemRetorno'

// mesmo padrão de e-mail do FormularioLogin e do FormularioContato
const REGEX_EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/

const MENSAGEM_TERMOS = 'É preciso aceitar os termos de uso e a política de privacidade.'
const MENSAGEM_CAPTCHA = 'Confirme que você não é um robô.'

// tira espaços das pontas (a senha é enviada exatamente como foi digitada)
const removerEspacos = (valor: string) => valor.trim()

// campos da tela; a confirmação de senha fica só aqui e não vai para a API
interface ValoresCriarConta {
  nome: string
  email: string
  senha: string
  confirmacaoSenha: string
  aceiteTermos: boolean
  tokenCaptcha: string
}

// formulário de cadastro; depois de criar a conta, a PaginaCriarConta percebe a sessão e redireciona
function FormularioCriarConta() {
  const { entrar } = useSessao()
  // erro devolvido pela API no último envio (ex.: "Este e-mail já está cadastrado.")
  const [erroApi, setErroApi] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    control,
    formState: { errors, isSubmitting },
  } = useForm<ValoresCriarConta>({
    defaultValues: { nome: '', email: '', senha: '', confirmacaoSenha: '', aceiteTermos: false, tokenCaptcha: '' },
  })
  // muda depois de cada envio com erro: o código do CAPTCHA só vale uma vez, então a caixa é reiniciada
  const [reinicioCaptcha, setReinicioCaptcha] = useState(0)

  // o mesmo aceite vale para o cadastro com o Google (o botão só funciona com ele marcado)
  const aceiteTermosMarcado = useWatch({ control, name: 'aceiteTermos' })

  async function enviar({ nome, email, senha, aceiteTermos, tokenCaptcha }: ValoresCriarConta) {
    setErroApi(null)

    try {
      // o perfil não é enviado: o backend sempre cria a conta como USUARIO
      entrar(await cadastrarUsuario({ nome, email, senha, aceiteTermos, tokenCaptcha }))
    } catch (e) {
      setErroApi(e instanceof ErroApi ? e.message : 'Não foi possível criar a conta. Tente novamente.')
      setReinicioCaptcha((atual) => atual + 1)
    }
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
        {/* limites iguais aos do UsuarioEntradaDTO (backend) */}
        <CampoTexto
          id="cadastro-nome"
          label="Nome"
          placeholder="Ex.: Maria Silva"
          autoComplete="name"
          register={register('nome', {
            setValueAs: removerEspacos,
            required: 'Informe o nome.',
            minLength: { value: 2, message: 'O nome deve ter entre 2 e 80 caracteres.' },
            maxLength: { value: 80, message: 'O nome deve ter entre 2 e 80 caracteres.' },
          })}
          erro={errors.nome?.message}
        />

        <CampoTexto
          id="cadastro-email"
          label="E-mail"
          type="email"
          placeholder="Ex.: voce@email.com"
          autoComplete="email"
          register={register('email', {
            setValueAs: removerEspacos,
            required: 'Informe o e-mail.',
            maxLength: { value: 100, message: 'O e-mail deve ter no máximo 100 caracteres.' },
            pattern: { value: REGEX_EMAIL, message: 'Informe um e-mail válido.' },
          })}
          erro={errors.email?.message}
        />

        {/* autoComplete="new-password": o gerenciador de senhas sugere uma senha nova */}
        <CampoTexto
          id="cadastro-senha"
          label="Senha (de 8 a 72 caracteres)"
          type="password"
          autoComplete="new-password"
          register={register('senha', {
            required: 'Informe a senha.',
            minLength: { value: 8, message: 'A senha deve ter entre 8 e 72 caracteres.' },
            maxLength: { value: 72, message: 'A senha deve ter entre 8 e 72 caracteres.' },
          })}
          erro={errors.senha?.message}
        />

        <CampoTexto
          id="cadastro-confirmacao-senha"
          label="Confirme a senha"
          type="password"
          autoComplete="new-password"
          register={register('confirmacaoSenha', {
            required: 'Confirme a senha.',
            validate: (valor, valores) => valor === valores.senha || 'As senhas não conferem.',
          })}
          erro={errors.confirmacaoSenha?.message}
        />

        {/* aceite dos termos: o link abre em outra aba para não perder o que já foi preenchido */}
        <div className="flex flex-col gap-[0.8rem]">
          <div className="flex items-start gap-[1.2rem]">
            <input
              id="cadastro-aceite"
              type="checkbox"
              aria-invalid={Boolean(errors.aceiteTermos)}
              aria-describedby={errors.aceiteTermos ? 'erro-cadastro-aceite' : undefined}
              className="mt-[0.3rem] h-[1.8rem] w-[1.8rem] shrink-0 accent-nav"
              {...register('aceiteTermos', { validate: (valor) => valor || MENSAGEM_TERMOS })}
            />
            <label htmlFor="cadastro-aceite" className="font-texto text-[1.5rem] leading-[1.6] text-text-dark">
              Li e aceito os{' '}
              <Link
                to="/privacidade"
                target="_blank"
                rel="noreferrer"
                className="font-semibold text-hover underline"
              >
                termos de uso e a política de privacidade
              </Link>
              .
            </label>
          </div>
          <small id="erro-cadastro-aceite" role="alert" className="min-h-[1.6rem] font-texto text-[1.2rem] text-erro">
            {errors.aceiteTermos?.message}
          </small>
        </div>

        {/* caixa "Não sou um robô": o cadastro com senha só sai com o código do Google */}
        <Controller
          name="tokenCaptcha"
          control={control}
          rules={{ required: MENSAGEM_CAPTCHA }}
          render={({ field, fieldState }) => (
            <CampoCaptcha
              id="cadastro-captcha"
              aoMudar={field.onChange}
              erro={fieldState.error?.message}
              reinicio={reinicioCaptcha}
            />
          )}
        />

        <hr className="h-[1.5px] border-none bg-separator-light" aria-hidden="true" />

        {/* mesmo botão verde de largura total dos outros formulários */}
        <button
          type="submit"
          disabled={isSubmitting}
          className="block w-full rounded-controle bg-card-green px-[2.4rem] py-[1.3rem] text-center font-texto text-[1.5rem] font-semibold text-title shadow-botao-verde transition-[background-color,transform,box-shadow] duration-300 hover:scale-[1.02] hover:bg-card-dark-green hover:text-text-light-yellow hover:shadow-botao-verde-hover active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-70 mobile-lg:px-[3rem] mobile-lg:py-[1.4rem] mobile-lg:text-[1.6rem] tablet:px-[3.6rem] tablet:py-[1.5rem]"
        >
          {isSubmitting ? 'Criando conta...' : 'Criar conta'}
        </button>
      </form>

      {/* "Cadastrar com Google": só aparece com VITE_GOOGLE_CLIENT_ID */}
      <EntrarComGoogle modo="cadastrar" aceiteTermos={aceiteTermosMarcado} />
    </>
  )
}

export default FormularioCriarConta
