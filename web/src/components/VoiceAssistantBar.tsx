import { useRef, useState, type FormEvent } from "react";
import { Check, Mic, MicOff, Send, Sparkles, X } from "lucide-react";
import { api, ApiClientError } from "../api/client";
import type { ArmazonDTO, VozResponse } from "../types/api";
import { formatClp } from "../utils/format";
import type { ArmazonDraft } from "./ArmazonModal";

interface SpeechRecognitionEventLike {
  results: {
    [index: number]: {
      [index: number]: { transcript: string };
    };
  };
}

interface SpeechRecognitionLike {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  start: () => void;
  stop: () => void;
  onresult: ((ev: SpeechRecognitionEventLike) => void) | null;
  onerror: ((ev: { error: string }) => void) | null;
  onend: (() => void) | null;
}

type SpeechRecognitionCtor = new () => SpeechRecognitionLike;

function getSpeechRecognitionCtor(): SpeechRecognitionCtor | null {
  const w = window as unknown as {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

interface VoiceAssistantBarProps {
  onInventoryChanged: (feedbackMessage: string) => void;
  onOpenCreateDraft: (draft: ArmazonDraft) => void;
}

const QUICK_EXAMPLES = [
  "Vendí un Solis 3025 negro",
  "Llegaron 3 Nordik 204",
  "Cuánto cuesta el Vento 88",
];

export function VoiceAssistantBar({
  onInventoryChanged,
  onOpenCreateDraft,
}: VoiceAssistantBarProps) {
  const [texto, setTexto] = useState("");
  const [listening, setListening] = useState(false);
  const [loading, setLoading] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [preview, setPreview] = useState<VozResponse | null>(null);
  const [selectedCandidateId, setSelectedCandidateId] = useState<number | null>(null);

  const recognitionRef = useRef<SpeechRecognitionLike | null>(null);
  const speechSupported = Boolean(getSpeechRecognitionCtor());

  function toggleListening() {
    if (listening) {
      recognitionRef.current?.stop();
      setListening(false);
      return;
    }

    const Ctor = getSpeechRecognitionCtor();
    if (!Ctor) {
      setError("Tu navegador no soporta dictado directo. Escribe el comando en la caja.");
      return;
    }

    setError(null);
    const rec = new Ctor();
    rec.lang = "es-CL";
    rec.interimResults = false;
    rec.maxAlternatives = 1;

    rec.onresult = (ev) => {
      const transcript = ev.results[0]?.[0]?.transcript?.trim() ?? "";
      if (transcript) {
        setTexto(transcript);
        void interpretText(transcript);
      }
    };
    rec.onerror = (ev) => {
      if (ev.error !== "aborted") {
        setError("No se pudo capturar audio. Verifica permisos de micrófono o escribe el comando.");
      }
      setListening(false);
    };
    rec.onend = () => {
      setListening(false);
    };

    recognitionRef.current = rec;
    setListening(true);
    rec.start();
  }

  async function interpretText(rawText: string) {
    const clean = rawText.trim();
    if (clean.length < 2) return;

    setLoading(true);
    setError(null);
    setPreview(null);
    try {
      const res = await api.procesarVoz(clean, false);
      setPreview(res);
      setSelectedCandidateId(res.armazon?.id ?? res.candidatos[0]?.id ?? null);
    } catch (err) {
      setError(
        err instanceof ApiClientError
          ? err.message
          : "No se pudo interpretar el comando de voz."
      );
    } finally {
      setLoading(false);
    }
  }

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    void interpretText(texto);
  }

  async function handleConfirmPreview() {
    if (!preview) return;
    const intent = preview.datosExtraidos;
    const cantidad = intent?.cantidad && intent.cantidad > 0 ? intent.cantidad : 1;

    if (preview.accion === "SUMAR" || preview.accion === "RESTAR") {
      const target: ArmazonDTO | undefined =
        preview.candidatos.find((c) => c.id === selectedCandidateId) ??
        preview.armazon ??
        preview.candidatos[0];
      if (!target) return;

      const delta = preview.accion === "SUMAR" ? cantidad : -cantidad;
      setConfirming(true);
      setError(null);
      try {
        const updated = await api.ajustarStock(target.id, delta, "VOZ", `Voz: ${texto.trim()}`);
        setPreview(null);
        setTexto("");
        onInventoryChanged(
          `Confirmado: ${updated.marca} ${updated.codigoModelo} ahora tiene stock ${updated.stock}.`
        );
      } catch (err) {
        setError(err instanceof ApiClientError ? err.message : "No se pudo aplicar el ajuste.");
      } finally {
        setConfirming(false);
      }
      return;
    }

    if (preview.accion === "CREAR" && intent) {
      if (intent.marca && intent.codigoModelo && intent.precio != null) {
        setConfirming(true);
        setError(null);
        try {
          const created = await api.crearArmazon({
            marca: intent.marca,
            codigoModelo: intent.codigoModelo,
            variante: intent.variante ?? "",
            precio: intent.precio,
            costo: 0,
            stock: cantidad,
            ubicacion: "SALA_VENTA",
            proveedor: intent.proveedor ?? null,
          });
          setPreview(null);
          setTexto("");
          onInventoryChanged(`Armazón creado: ${created.marca} ${created.codigoModelo}.`);
        } catch (err) {
          setError(err instanceof ApiClientError ? err.message : "No se pudo crear el armazón.");
        } finally {
          setConfirming(false);
        }
      } else {
        onOpenCreateDraft({
          marca: intent.marca ?? "",
          codigoModelo: intent.codigoModelo ?? "",
          variante: intent.variante ?? "",
          precio: intent.precio,
          stock: cantidad,
          proveedor: intent.proveedor ?? "",
        });
        setPreview(null);
      }
    }
  }

  return (
    <section className="voice-bar" aria-label="Asistente por voz con IA">
      <form className="voice-input-row" onSubmit={handleSubmit}>
        <button
          type="button"
          className={`btn-mic ${listening ? "listening" : ""}`}
          onClick={toggleListening}
          disabled={!speechSupported || loading}
          title={
            speechSupported
              ? listening
                ? "Detener dictado"
                : "Dictar comando por micrófono"
              : "Micrófono Web Speech no soportado en este navegador"
          }
          aria-label={listening ? "Detener dictado" : "Dictar por micrófono"}
        >
          {listening ? <MicOff size={20} /> : <Mic size={20} />}
        </button>

        <input
          type="text"
          className="voice-text-input"
          placeholder={
            listening
              ? "Escuchando en español (es-CL)..."
              : 'Asistente IA: dicta o escribe (ej. "Vendí un Solis 3025 negro")'
          }
          maxLength={300}
          value={texto}
          onChange={(e) => setTexto(e.target.value)}
        />

        <button
          type="submit"
          className="btn btn-primary"
          disabled={loading || texto.trim().length < 2}
        >
          <Sparkles size={16} />
          <span>{loading ? "Analizando..." : "Interpretar"}</span>
        </button>
      </form>

      <div className="voice-hints">
        <span>Ejemplos rápidos:</span>
        {QUICK_EXAMPLES.map((ex) => (
          <button
            key={ex}
            type="button"
            className="voice-chip"
            onClick={() => {
              setTexto(ex);
              void interpretText(ex);
            }}
          >
            “{ex}”
          </button>
        ))}
      </div>

      {error && (
        <div className="alert alert-error" style={{ marginTop: 12, marginBottom: 0 }}>
          <span>{error}</span>
        </div>
      )}

      {preview && (
        <div className="voice-preview" role="region" aria-live="polite">
          <div className="voice-preview-header">
            <span className="voice-action-badge">
              <Send size={12} /> {preview.accion}
              {preview.requiereConfirmacion ? " · PENDIENTE DE CONFIRMACIÓN" : ""}
            </span>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => setPreview(null)}
              aria-label="Cerrar resultado de voz"
            >
              <X size={14} />
            </button>
          </div>

          <p className="voice-preview-msg">{preview.mensajeConfirmacion}</p>

          {preview.candidatos.length > 0 && preview.accion !== "CREAR" && (
            <div className="candidate-list">
              {preview.candidatos.map((cand) => {
                const isSelected = cand.id === selectedCandidateId;
                return (
                  <button
                    key={cand.id}
                    type="button"
                    className={`candidate-btn ${isSelected ? "selected" : ""}`}
                    onClick={() => setSelectedCandidateId(cand.id)}
                  >
                    <div>
                      <strong>
                        {cand.marca} <span className="mono">{cand.codigoModelo}</span>
                      </strong>
                      {cand.variante && (
                        <span style={{ color: "var(--ink-600)", marginLeft: 8 }}>{cand.variante}</span>
                      )}
                    </div>
                    <div className="mono" style={{ fontSize: "0.86rem", fontWeight: 700 }}>
                      {formatClp(cand.precio)} · Stock: {cand.stock}
                    </div>
                  </button>
                );
              })}
            </div>
          )}

          {preview.requiereConfirmacion && (
            <div className="voice-preview-actions">
              <button
                type="button"
                className="btn btn-primary"
                disabled={confirming}
                onClick={handleConfirmPreview}
              >
                <Check size={16} />
                <span>
                  {confirming
                    ? "Aplicando..."
                    : preview.accion === "CREAR" &&
                        (!preview.datosExtraidos?.marca ||
                          !preview.datosExtraidos?.codigoModelo ||
                          preview.datosExtraidos?.precio == null)
                      ? "Completar en formulario"
                      : "Confirmar acción"}
                </span>
              </button>

              {preview.accion === "CREAR" && preview.datosExtraidos && (
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => {
                    onOpenCreateDraft({
                      marca: preview.datosExtraidos?.marca ?? "",
                      codigoModelo: preview.datosExtraidos?.codigoModelo ?? "",
                      variante: preview.datosExtraidos?.variante ?? "",
                      precio: preview.datosExtraidos?.precio,
                      stock: preview.datosExtraidos?.cantidad ?? 1,
                      proveedor: preview.datosExtraidos?.proveedor ?? "",
                    });
                    setPreview(null);
                  }}
                >
                  Editar antes de crear
                </button>
              )}

              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => setPreview(null)}
              >
                Cancelar
              </button>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
