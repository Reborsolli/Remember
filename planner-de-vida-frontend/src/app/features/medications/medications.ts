import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatIconModule } from '@angular/material/icon';
import { ApiService, Medication, MedicationDay } from '../../core/api.service';
import { timeout, finalize } from 'rxjs/operators';

type NotificationType = 'browser' | 'whatsapp' | 'call' | 'whatsapp-call';

@Component({
  selector: 'app-medications',
  standalone: true,
  imports: [MatIconModule, FormsModule],
  templateUrl: './medications.html',
  styleUrl: './medications.scss'
})
export class Medications implements OnInit {
  private api = inject(ApiService);
  private cdr = inject(ChangeDetectorRef);
  private notificationTimers: number[] = [];
  items: MedicationDay[] = [];
  loading = true;
  error = '';
  modalOpen = false;
  saving = false;
  readingRecipe = false;
  recipeText = '';
  recipeImage = '';
  ocrMessage = '';
  notificationPermission = typeof Notification !== 'undefined' ? Notification.permission : 'default';

  form: Medication = {
    id: 0, name: '', time: '08:00', dosage: '', quantity: '1 comprimido',
    frequency: '1 vez ao dia', startDate: '', endDate: '',
    notes: '', notificationType: 'browser', active: true
  };

  ngOnInit(): void {
    this.form.startDate = this.api.isoToday();
    this.load();
    void this.requestNotificationPermission();
  }

  private emptyForm(): Medication {
    return {
      id: 0, name: '', time: '08:00', dosage: '', quantity: '1 comprimido',
      frequency: '1 vez ao dia', startDate: this.api.isoToday(), endDate: '',
      notes: '', notificationType: 'browser', active: true
    };
  }

  load() {
    this.loading = true;
    this.error = '';
    // A tela de medicamentos usa o endpoint próprio. Assim, um problema em
    // outra parte do dashboard não deixa esta página presa em "Carregando...".
    this.api.medications().subscribe({
      next: medications => {
        this.items = (medications ?? []).map(item => ({ ...item, taken: false }));
        // A lista principal já está pronta. Não espere a consulta das doses
        // tomadas para liberar a tela, evitando ficar presa em "Carregando...".
        this.loading = false;
        this.scheduleBrowserNotifications();
        this.cdr.detectChanges();
        this.loadTakenToday();
      },
      error: error => {
        console.error('[MEDICATION] Erro ao carregar medicamentos:', error);
        this.items = [];
        this.loading = false;
        this.error = 'Não foi possível carregar seus medicamentos. Verifique se o backend está aberto.';
        this.cdr.detectChanges();
      }
    });
  }

  private loadTakenToday() {
    this.api.medicationTaken(this.api.isoToday()).subscribe({
      next: takenIds => {
        const taken = new Set(takenIds);
        this.items = this.items.map(item => ({ ...item, taken: taken.has(item.id) }));
        this.loading = false;
        this.scheduleBrowserNotifications();
        this.cdr.detectChanges();
      },
      error: error => {
        console.error('[MEDICATION] Erro ao carregar doses tomadas:', error);
        this.loading = false;
        // A falha desta consulta não impede a exibição dos medicamentos.
        this.scheduleBrowserNotifications();
        this.cdr.detectChanges();
      }
    });
  }

  openNew() {
    this.form = this.emptyForm();
    this.recipeText = ''; this.recipeImage = ''; this.ocrMessage = '';
    this.modalOpen = true;
  }

  closeModal() {
    this.modalOpen = false; this.readingRecipe = false; this.saving = false;
  }

  edit(item: MedicationDay) {
    this.form = { ...item, id: item.id, notificationType: item.notificationType ?? 'browser' };
    this.recipeText = ''; this.recipeImage = ''; this.ocrMessage = '';
    this.modalOpen = true;
  }

  async requestNotificationPermission() {
    if (typeof Notification === 'undefined') return;
    if (Notification.permission === 'default') {
      try { this.notificationPermission = await Notification.requestPermission(); }
      catch { this.notificationPermission = 'denied'; }
    }
  }

  async save() {
    if (!this.form.name.trim() || !this.form.time) return;
    this.saving = true; this.error = '';
    const payload: Partial<Medication> = {
      name: this.form.name.trim(), time: this.form.time,
      dosage: this.form.dosage?.trim(), quantity: this.form.quantity?.trim(),
      frequency: this.form.frequency?.trim(), startDate: this.form.startDate || undefined,
      endDate: this.form.endDate || undefined, notes: this.form.notes?.trim(),
      notificationType: this.form.notificationType ?? 'browser', active: true
    };
    console.log('[MEDICATION] Enviando cadastro para o backend:', payload);
    const request = this.form.id ? this.api.updateMedication(this.form.id, payload) : this.api.createMedication(payload);
    request.pipe(
      timeout(60000),
      finalize(() => {
        this.saving = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: saved => {
        console.log('[MEDICATION] Cadastro concluído:', saved);
        this.closeModal();
        this.load();
      },
      error: e => {
        console.error('[MEDICATION] Falha ao salvar:', e);
        this.error = e?.name === 'TimeoutError'
          ? 'O servidor não respondeu em 60 segundos. Verifique sua conexão e tente novamente.'
          : 'Não foi possível salvar. Veja o erro no Console e no terminal do Spring.';
      }
    });
  }

  toggle(item: MedicationDay) {
    const previous = item.taken; item.taken = !previous;
    this.api.toggleMedication(item.id).subscribe({
      next: () => this.loadTakenToday(),
      error: e => { console.error(e); item.taken = previous; this.error = 'Não foi possível atualizar esta dose.'; }
    });
  }

  delete(item: Medication) {
    if (!confirm('Apagar este medicamento?')) return;
    this.api.deleteMedication(item.id).subscribe({ next: () => this.load(), error: () => this.error = 'Não foi possível apagar o medicamento.' });
  }

  async onRecipeSelected(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;

    this.recipeImage = URL.createObjectURL(file);
    this.readingRecipe = true;
    this.ocrMessage = 'Preparando a leitura da receita…';
    this.error = '';

    let worker: any = null;

    try {
      // O OCR roda no navegador e pode depender do download do motor/idioma.
      // Limitamos a operação para nunca deixar a tela presa em "Lendo receita...".
      const OCR_TIMEOUT = 30000;

      const ocrPromise = (async () => {
        this.ocrMessage = 'Lendo a receita… isso pode levar alguns segundos.';

        const tesseract = await import('tesseract.js');
        worker = await tesseract.default.createWorker('por');

        const result = await worker.recognize(file);
        return result.data.text.trim();
      })();

      const timeoutPromise = new Promise<string>((_, reject) => {
        window.setTimeout(
          () => reject(new Error('OCR_TIMEOUT')),
          OCR_TIMEOUT
        );
      });

      this.recipeText = await Promise.race([
        ocrPromise,
        timeoutPromise
      ]);

      this.fillFromRecipeText(this.recipeText);

      this.ocrMessage = this.recipeText
        ? 'Confira os dados abaixo. A leitura da receita é uma sugestão e precisa ser confirmada por você.'
        : 'Não consegui ler o texto. Você pode preencher os campos manualmente.';
    } catch (e) {
      console.error('[MEDICATION][OCR] Falha ao ler receita:', e);

      this.recipeText = '';

      this.ocrMessage =
        e instanceof Error && e.message === 'OCR_TIMEOUT'
          ? 'A leitura demorou demais. Você pode preencher os dados manualmente ou tentar uma foto mais nítida.'
          : 'Não consegui ler essa foto. Você pode preencher os dados manualmente.';
    } finally {
      if (worker) {
        try {
          await worker.terminate();
        } catch (terminateError) {
          console.warn('[MEDICATION][OCR] Não foi possível encerrar o OCR:', terminateError);
        }
      }

      this.readingRecipe = false;
      this.cdr.detectChanges();
    }
  }

  private fillFromRecipeText(text: string) {
    const lines = text.split(/\r?\n/).map(line => line.replace(/\s+/g, ' ').trim()).filter(Boolean);
    const clean = lines.join(' ');
    if (!clean) return;

    const dosagePattern = /\b\d+(?:[,.]\d+)?\s*(?:mg\/ml|mg|g|mcg|µg|ml)\b/i;
    const dosage = clean.match(dosagePattern);
    if (dosage && !this.form.dosage) this.form.dosage = dosage[0];

    if (!this.form.name) {
      const dosageLine = lines.find(line => dosagePattern.test(line));
      const dosageInLine = dosageLine?.match(dosagePattern);
      if (dosageLine && dosageInLine?.index !== undefined) {
        const name = dosageLine.slice(0, dosageInLine.index)
          .replace(/^\s*\d+[\s.)-]*/, '')
          .replace(/^\s*(?:medicamento|nome(?: do medicamento)?)\s*[:\-]?\s*/i, '')
          .replace(/^\s*(?:uso\s+(?:oral|externo|tópico))\s*[:\-]?\s*/i, '')
          .replace(/[\s,:;.-]+$/, '')
          .trim();
        if (name && !/^(?:receita|prescrição|prescricao)$/i.test(name)) this.form.name = name;
      }
    }

    const time = clean.match(/\b(?:[01]?\d|2[0-3])[:h][0-5]\d\b/);
    if (time) this.form.time = time[0].replace('h', ':');

    const every = clean.match(/(?:a cada|de)\s+(\d+)\s*(?:h|horas)/i);
    if (every) this.form.frequency = 'A cada ' + every[1] + ' horas';

    const qty = clean.match(/\b(\d+)\s*(?:comprimido(?:s)?|cápsula(?:s)?|gotas?)\b/i);
    if (qty) this.form.quantity = qty[1] + ' ' + qty[0].split(' ').slice(1).join(' ');
  }

  private scheduleBrowserNotifications() {
    if (typeof window === 'undefined' || typeof Notification === 'undefined') return;
    this.notificationTimers.forEach(timer => window.clearTimeout(timer));
    this.notificationTimers = [];
    if (Notification.permission !== 'granted') return;

    const now = new Date();
    for (const item of this.items) {
      if (!item.active || (item.notificationType && item.notificationType !== 'browser')) continue;
      const [hours, minutes] = String(item.time || '').slice(0, 5).split(':').map(Number);
      if (!Number.isFinite(hours) || !Number.isFinite(minutes)) continue;

      const dose = new Date(now);
      dose.setHours(hours, minutes, 0, 0);
      if (dose.getTime() <= now.getTime()) dose.setDate(dose.getDate() + 1);

      const delay = dose.getTime() - now.getTime();
      const timer = window.setTimeout(() => {
        try {
          new Notification('💊 Hora do medicamento', {
            body: item.quantity ? `${item.name} — ${item.quantity}${item.dosage ? ' (' + item.dosage + ')' : ''}` : item.name,
            tag: 'medication-' + item.id,
            requireInteraction: true
          });
        } catch {}
        this.scheduleBrowserNotifications();
      }, delay);
      this.notificationTimers.push(timer);
    }
  }

  formatTime(value: string) { return value?.slice(0, 5) || '--:--'; }
  trackById(_: number, item: Medication) { return item.id; }
}