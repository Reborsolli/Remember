import { ChangeDetectorRef, Component, inject, NgZone } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, Note } from '../../core/api.service';

interface NoteFolder { id: string; name: string; fixed: boolean; }

@Component({ selector: 'app-notes', standalone: true, imports: [FormsModule], templateUrl: './notes.html', styleUrl: './notes.scss' })
export class Notes {
  api = inject(ApiService);
  private zone = inject(NgZone);
  private changeDetector = inject(ChangeDetectorRef);
  items: Note[] = [];
  folders: NoteFolder[] = [];
  selectedFolderId: string | null = null;
  modal: 'folder' | 'note' | null = null;
  editingNote: Note | null = null;
  confirmDeleteNote: Note | null = null;
  modalTitle = '';
  modalContent = '';
  confirmDeleteFolder: NoteFolder | null = null;
  isRecording = false;
  speechSupported = false;
  voiceError = '';
  voiceStatus = 'Pronto para ouvir';
  private recognition: any = null;
  private voiceBaseContent = '';
  private voiceSessionInterimContent = '';
  private voiceFinalResults = new Map<number, string>();
  private voiceInterimResults = new Map<number, string>();
  private keepVoiceListening = false;
  private voiceRestartTimer: number | null = null;
  private readonly foldersKey = 'remember-note-folders';
  private readonly noteFoldersKey = 'remember-note-folder-map';

  constructor() {
    this.loadFolders();
    this.load();
    this.setupSpeechRecognition();
  }
  get selectedFolder(): NoteFolder | null { return this.folders.find(folder => folder.id === this.selectedFolderId) ?? null; }
  get folderNotes(): Note[] { if (!this.selectedFolderId) return []; return this.items.filter(note => this.folderIdFor(note.id) === this.selectedFolderId); }
  get uncategorizedCount(): number { return this.items.filter(note => !this.folderIdFor(note.id)).length; }
  load() { this.api.notes().subscribe({ next: notes => this.items = notes ?? [] }); }

  loadFolders() {
    if (typeof window === 'undefined') return;
    const fixedFolders: NoteFolder[] = [
      { id: 'diario', name: 'Diário', fixed: true },
      { id: 'compras', name: 'Compras', fixed: true },
      { id: 'medico', name: 'Médico', fixed: true }
    ];
    try {
      const saved = JSON.parse(window.localStorage.getItem(this.foldersKey) ?? '[]');
      const custom = Array.isArray(saved) ? saved.filter((folder: Partial<NoteFolder>) => folder?.id && folder?.name && !['diario','compras','medico','geral'].includes(String(folder.id))).map((folder: Partial<NoteFolder>) => ({ id: String(folder.id), name: String(folder.name), fixed: false })) : [];
      this.folders = [...fixedFolders, ...custom];
    } catch { this.folders = fixedFolders; }
    this.saveFolders();
    if (!this.selectedFolderId || !this.folders.some(folder => folder.id === this.selectedFolderId)) this.selectedFolderId = null;
  }
  saveFolders() { if (typeof window !== 'undefined') window.localStorage.setItem(this.foldersKey, JSON.stringify(this.folders.filter(folder => !folder.fixed))); }
  private noteFolderMap(): Record<string, string> {
    if (typeof window === 'undefined') return {};
    try { const saved = JSON.parse(window.localStorage.getItem(this.noteFoldersKey) ?? '{}'); return saved && typeof saved === 'object' ? saved : {}; } catch { return {}; }
  }
  private saveNoteFolderMap(map: Record<string, string>) { if (typeof window !== 'undefined') window.localStorage.setItem(this.noteFoldersKey, JSON.stringify(map)); }
  folderIdFor(noteId: number): string | null { return this.noteFolderMap()[String(noteId)] ?? null; }
  folderCount(folderId: string): number { return this.items.filter(note => this.folderIdFor(note.id) === folderId).length; }
  selectFolder(folderId: string) { this.selectedFolderId = folderId; }
  backToFolders() { this.selectedFolderId = null; }
  addFolder() { this.modal = 'folder'; this.modalTitle = ''; this.modalContent = ''; }
  deleteFolder(folder: NoteFolder, event: Event) {
    event.stopPropagation();
    if (folder.fixed) return;
    this.confirmDeleteFolder = folder;
  }

  cancelDeleteFolder() {
    this.confirmDeleteFolder = null;
  }

  confirmDelete() {
    const folder = this.confirmDeleteFolder;
    if (!folder || folder.fixed) return;

    const map = this.noteFolderMap();
    for (const note of this.items) {
      if (map[String(note.id)] === folder.id) delete map[String(note.id)];
    }

    this.saveNoteFolderMap(map);
    this.folders = this.folders.filter(item => item.id !== folder.id);
    this.saveFolders();

    if (this.selectedFolderId === folder.id) this.selectedFolderId = null;
    this.confirmDeleteFolder = null;
  }
  add() {
    if (!this.selectedFolderId) return;
    this.editingNote = null;
    this.modal = 'note';
    this.modalTitle = '';
    this.modalContent = '';
  }

  openNote(note: Note) {
    this.editingNote = note;
    this.modal = 'note';
    this.modalTitle = note.title ?? '';
    this.modalContent = note.content ?? '';
  }

  requestDeleteNote(note: Note, event?: Event) {
    event?.stopPropagation();
    this.confirmDeleteNote = note;
  }

  cancelDeleteNote() {
    this.confirmDeleteNote = null;
  }

  confirmDeleteNoteAction() {
    const note = this.confirmDeleteNote;
    if (!note) return;

    this.api.deleteNote(note.id).subscribe({
      next: () => {
        const map = this.noteFolderMap();
        delete map[String(note.id)];
        this.saveNoteFolderMap(map);
        this.items = this.items.filter(item => item.id !== note.id);
        if (this.editingNote?.id === note.id) this.closeModal();
        this.confirmDeleteNote = null;
      },
      error: error => {
        console.error('Erro ao excluir nota:', error);
      }
    });
  }

  private setupSpeechRecognition() {
    if (typeof window === 'undefined') return;
    const SpeechRecognition = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    if (!SpeechRecognition) return;

    this.speechSupported = true;
    this.recognition = new SpeechRecognition();
    this.recognition.lang = 'pt-BR';
    // Resultados provisórios fazem as palavras aparecerem enquanto a pessoa fala.
    // O Chrome pode encerrar uma sessão; nesse caso reiniciamos sem perder o texto final.
    this.recognition.continuous = true;
    this.recognition.interimResults = true;

    this.recognition.onstart = () => this.zone.run(() => {
      this.voiceError = '';
      this.voiceStatus = 'Microfone ativo — fale agora';
      this.isRecording = true;
    });
    this.recognition.onaudiostart = () => this.zone.run(() => {
      this.voiceStatus = 'Microfone captando áudio…';
    });
    this.recognition.onspeechstart = () => this.zone.run(() => {
      this.voiceStatus = 'Transcrevendo sua fala em tempo real…';
    });
    this.recognition.onend = () => this.zone.run(() => {
      const resultIndexes = new Set([...this.voiceFinalResults.keys(), ...this.voiceInterimResults.keys()]);
      const recognizedText = this.formatVoicePunctuation([...resultIndexes]
        .sort((left, right) => left - right)
        .map(index => this.voiceFinalResults.get(index) ?? this.voiceInterimResults.get(index) ?? '')
        .filter(Boolean)
        .join(' ')
        .trim());
      if (recognizedText) {
        this.voiceBaseContent = [this.voiceBaseContent, recognizedText].filter(Boolean).join(' ').trim();
      }
      this.voiceSessionInterimContent = '';
      this.voiceFinalResults.clear();
      this.voiceInterimResults.clear();
      this.modalContent = this.voiceBaseContent;

      if (!this.keepVoiceListening) {
        this.isRecording = false;
        this.voiceStatus = 'Gravação parada';
        this.changeDetector.detectChanges();
        return;
      }

      this.voiceStatus = 'Pausa detectada — continuando a ouvir…';
      this.changeDetector.detectChanges();
      this.restartVoiceRecognition();
    });
    this.recognition.onerror = (event: any) => this.zone.run(() => {
      const error = String(event?.error ?? '');
      if (error === 'not-allowed' || error === 'service-not-allowed') {
        this.keepVoiceListening = false;
        this.isRecording = false;
        this.voiceStatus = 'Microfone bloqueado';
        this.voiceError = 'O Chrome bloqueou o microfone. Clique no cadeado ao lado do endereço e permita o microfone.';
        this.changeDetector.detectChanges();
        return;
      }
      if (error === 'audio-capture') {
        this.keepVoiceListening = false;
        this.isRecording = false;
        this.voiceStatus = 'Microfone indisponível';
        this.voiceError = 'Não consegui acessar o microfone. Verifique se ele está conectado e se nenhum outro programa está usando-o.';
        this.changeDetector.detectChanges();
        return;
      }
      if (error === 'network') {
        this.keepVoiceListening = false;
        this.isRecording = false;
        this.voiceStatus = 'Reconhecimento interrompido';
        this.voiceError = 'A conexão com o serviço de reconhecimento foi interrompida. O texto capturado foi mantido; tente novamente quando a conexão estiver estável.';
        this.changeDetector.detectChanges();
        return;
      }
      if (error !== 'no-speech') {
        this.voiceStatus = 'Não ouvi uma frase';
        this.voiceError = 'Não consegui entender o áudio. Tente falar novamente mais perto do microfone.';
      }
      this.changeDetector.detectChanges();
    });
    this.recognition.onresult = (event: any) => this.zone.run(() => {
      const resultIndex = Number.isInteger(event.resultIndex)
        ? Math.max(0, Math.min(event.resultIndex, event.results.length))
        : 0;

      for (let i = resultIndex; i < event.results.length; i++) {
        const index = i;
        const transcript = String(event.results[i][0]?.transcript ?? '').trim();
        if (!transcript) continue;

        if (event.results[i].isFinal) {
          this.voiceFinalResults.set(index, transcript);
          this.voiceInterimResults.delete(index);
        } else if (!this.voiceFinalResults.has(index)) {
          this.voiceInterimResults.set(index, transcript);
        }
      }

      const resultIndexes = new Set([...this.voiceFinalResults.keys(), ...this.voiceInterimResults.keys()]);
      const orderedResults = [...resultIndexes]
        .sort((left, right) => left - right)
        .map(index => this.voiceFinalResults.get(index) ?? this.voiceInterimResults.get(index) ?? '');
      this.voiceSessionInterimContent = [...this.voiceInterimResults.entries()]
        .sort(([left], [right]) => left - right)
        .map(([, transcript]) => transcript)
        .join(' ')
        .replace(/\s+/g, ' ')
        .trim();
      this.modalContent = [
        this.voiceBaseContent,
        this.formatVoicePunctuation(orderedResults.join(' ').replace(/\s+/g, ' ').trim())
      ].filter(Boolean).join(' ').replace(/\s+/g, ' ').trim();

      this.voiceStatus = this.voiceSessionInterimContent
        ? 'Sua fala está aparecendo na nota…'
        : 'Texto reconhecido — pode continuar falando';

      // Força a atualização visual do campo mesmo em aplicações Angular sem Zone.js.
      this.changeDetector.detectChanges();
    });
  }

  private formatVoicePunctuation(text: string): string {
    const punctuation: Record<string, string> = {
      'vírgula': ',',
      'virgula': ',',
      'ponto': '.',
      'ponto final': '.',
      'ponto e vírgula': ';',
      'dois pontos': ':',
      'interrogação': '?',
      'ponto de interrogação': '?',
      'exclamação': '!',
      'ponto de exclamação': '!'
    };
    const commands = Object.keys(punctuation).sort((left, right) => right.length - left.length).join('|');

    return text
      .replace(new RegExp(`(^|\\s)(${commands})(?=\\s|$)`, 'gi'), (_match, prefix: string, command: string) =>
        `${prefix}${punctuation[command.toLocaleLowerCase('pt-BR')] ?? punctuation[command.toLowerCase()]}`
      )
      .replace(/\s+([,.;:!?])/g, '$1')
      .replace(/([,;:!?])(?=\S)/g, '$1 ')
      .replace(/\s+/g, ' ')
      .trim();
  }

  private restartVoiceRecognition(attempt = 0) {
    if (this.voiceRestartTimer !== null) window.clearTimeout(this.voiceRestartTimer);
    this.voiceRestartTimer = window.setTimeout(() => {
      this.voiceRestartTimer = null;
      if (!this.keepVoiceListening || !this.recognition) return;

      try {
        this.recognition.start();
      } catch {
        if (attempt < 5) {
          this.restartVoiceRecognition(attempt + 1);
          return;
        }

        this.keepVoiceListening = false;
        this.isRecording = false;
        this.voiceStatus = 'Gravação pausada';
        this.voiceError = 'O navegador interrompeu a escuta. O texto reconhecido foi mantido; toque no microfone para continuar.';
        this.changeDetector.detectChanges();
      }
    }, attempt === 0 ? 50 : 250);
  }

  private clearVoiceRestartTimer() {
    if (this.voiceRestartTimer === null) return;
    window.clearTimeout(this.voiceRestartTimer);
    this.voiceRestartTimer = null;
  }

  toggleVoiceNote() {
    if (!this.speechSupported || !this.recognition) {
      this.voiceStatus = 'Transcrição por voz indisponível';
      this.voiceError = 'Este navegador não disponibilizou o reconhecimento de voz. No Chrome, verifique também a permissão do microfone para localhost.';
      return;
    }

    if (this.isRecording) {
      this.keepVoiceListening = false;
      this.clearVoiceRestartTimer();
      this.isRecording = false;
      this.voiceStatus = 'Gravação parada';
      this.changeDetector.detectChanges();
      try { this.recognition.stop(); } catch {}
      return;
    }

    this.voiceError = '';
    this.voiceStatus = 'Iniciando microfone…';
    this.clearVoiceRestartTimer();
    this.voiceBaseContent = this.modalContent.trim();
    this.voiceSessionInterimContent = '';
    this.voiceFinalResults.clear();
    this.voiceInterimResults.clear();
    this.keepVoiceListening = true;
    try {
      this.recognition.start();
    } catch {
      this.keepVoiceListening = false;
      this.isRecording = false;
      this.voiceStatus = 'Não foi possível iniciar';
      this.voiceError = 'Não consegui iniciar o microfone. Tente clicar novamente.';
    }
  }
  closeModal() {
    this.keepVoiceListening = false;
    this.clearVoiceRestartTimer();
    if (this.recognition && this.isRecording) {
      try { this.recognition.stop(); } catch {}
    }
    this.isRecording = false;
 this.modal = null; this.modalTitle = ''; this.modalContent = ''; this.editingNote = null; }
  saveModal() {
    const title = this.modalTitle.trim();
    if (!title) return;
    if (this.modal === 'folder') {
      const folder: NoteFolder = { id: 'folder-' + Date.now(), name: title, fixed: false };
      this.folders = [...this.folders, folder]; this.saveFolders(); this.selectedFolderId = folder.id; this.closeModal(); return;
    }
    if (this.modal === 'note' && this.selectedFolderId) {
      const request = this.editingNote
        ? this.api.updateNote(this.editingNote.id, { title, content: this.modalContent.trim() })
        : this.api.createNote({ title, content: this.modalContent.trim() });

      request.subscribe({
        next: note => {
          const map = this.noteFolderMap();
          if (!this.editingNote) {
            map[String(note.id)] = this.selectedFolderId!;
            this.saveNoteFolderMap(map);
          }
          this.load();
          this.closeModal();
        },
        error: error => console.error('Erro ao salvar nota:', error)
      });
    }
  }
  moveNote(note: Note) {
    if (!this.folders.length) return;
    const names = this.folders.map((folder, index) => (index + 1) + '. ' + folder.name).join('\n');
    const choice = prompt('Mover "' + note.title + '" para qual pasta?\n\n' + names);
    const index = Number(choice) - 1;
    if (!Number.isInteger(index) || index < 0 || index >= this.folders.length) return;
    const map = this.noteFolderMap(); map[String(note.id)] = this.folders[index].id; this.saveNoteFolderMap(map);
  }
  trackFolder(folder: NoteFolder) { return folder.id; }
  trackNote(note: Note) { return note.id; }
}