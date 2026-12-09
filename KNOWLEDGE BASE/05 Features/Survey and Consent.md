# Survey and Consent

## What it is

Two optional screens after the last photo: a **consent** (disclaimer) the guest must accept, optionally with a finger **signature**, and a short **survey** of up to 10 questions. Both are off by default.

## How it works

**In plain words.** If consent is on, the guest reads your text and taps **Saya setuju** (I agree) or **Saya tidak setuju** (I don't agree). Not agreeing deletes their photos after one more confirmation. If the survey is on, they answer one question per page. Answers can be printed on the strip when the layout has survey fields, and exported as CSV.

**Technical details.**
- Gate after capture (`ui/capture/GateFlow.kt`), before processing. Idle timeout 2 minutes; restarts on touch. An unanswered consent counts as declined.
- Config: `disclaimer.enabled`, `disclaimer.text` (empty → "Saya setuju foto saya boleh digunakan oleh penyelenggara acara."), `disclaimer.signature`; `survey.enabled`, `survey.questions` (max 10; type choice or text; `required`; new choice questions start with Yes/No).
- The signature is saved as `files/media/<event>/signatures/sig_<session>.png` and can fill a layout field with source `signature`.
- Answers are stored in table `survey_answer`; layout fields with source `surveyAnswer` and `answerIndex` 1–10 print them.
- Declined consent → the session is discarded (files deleted, state cancelled).

## How to use it

Tile **Survei & Persetujuan**:
1. **Minta tamu menyetujui** → type the **Teks pernyataan** → optional **Minta tanda tangan**.
2. **Tampilkan survei** → **Tambah pertanyaan** → type the question, choose **Pilihan ganda** or **Teks bebas**, mark **Wajib** if needed, add choices.
3. After the event: **Ekspor jawaban (CSV)**.

## Settings

| Setting | Default | Limits |
|---|---|---|
| Ask guests to agree | off | — |
| Disclaimer text | empty → default text | — |
| Ask for a signature | off | — |
| Show the survey | off | — |
| Questions | none | max 10 |

## Limits and known gaps

- No per-question skip logic or branching.
- The consent screen is in the guest's flow after the photos (the photos are taken before the guest agrees).
- Answers stay on the tablet; there is no online survey.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| "Pertanyaan pilihan ganda butuh minimal satu pilihan" | Removing the last choice | Change the type to Teks bebas instead. |
| "Batas 10 pertanyaan sudah tercapai" | 10 questions | Remove one. |
| "Belum ada jawaban" on export | No answers yet | — |
| Signature doesn't print | Layout has no signature field | Use a layout with a `signature` field. |
