import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ChatService } from '../services/chat.service';
import { AuthService } from '../services/auth.service';
import { httpErrorMessage } from '../utils/http-error';
import { MarkdownPipe } from '../utils/markdown.pipe';

interface ChatMessage {
  role: 'user' | 'bot';
  text: string;
  time: Date;
  error?: boolean;
}

const WELCOME = 'Bonjour ! Je suis l’assistant E-Bank. Posez-moi une question sur les clients ou les comptes.';

@Component({
  selector: 'app-chat',
  imports: [DatePipe, MarkdownPipe],
  templateUrl: './chat.html',
  styleUrl: './chat.css',
})
export class Chat {
  private chatService = inject(ChatService);
  protected readonly auth = inject(AuthService);
  private lastQuery = '';
  private messagesBox = viewChild<ElementRef<HTMLDivElement>>('messagesBox');

  protected readonly suggestions = [
    'Liste tous les clients',
    'Quels sont les comptes du client 1 ?',
    'Quel est le solde total des comptes épargne ?',
    'Crée un client nommé Sara avec l’email sara@gmail.com',
  ];

  protected readonly messages = signal<ChatMessage[]>([{ role: 'bot', text: WELCOME, time: new Date() }]);
  protected readonly question = signal('');
  protected readonly loading = signal(false);
  protected readonly copiedIndex = signal<number | null>(null);

  send(text = this.question()) {
    const query = text.trim();
    if (!query || this.loading()) return;
    this.lastQuery = query;
    this.messages.update((m) => [...m, { role: 'user', text: query, time: new Date() }]);
    this.question.set('');
    this.loading.set(true);
    this.scrollDown();

    // ebank-bot (via la gateway) : le LLM appelle les outils MCP de customer-service et ebank-service
    this.chatService.ask(query).subscribe({
      next: (answer) => this.addBotMessage(answer || '(réponse vide)'),
      error: (err) => this.addBotMessage(httpErrorMessage(err), true),
    });
  }

  /** Renvoie la derniere question apres un echec (coupure reseau, modele indisponible). */
  retry() {
    // retire la reponse d'erreur et la question, puis renvoie cette derniere
    this.messages.update((m) => m.slice(0, -2));
    this.send(this.lastQuery);
  }

  clear() {
    this.messages.set([{ role: 'bot', text: WELCOME, time: new Date() }]);
  }

  copy(text: string, index: number) {
    navigator.clipboard?.writeText(text).then(() => {
      this.copiedIndex.set(index);
      setTimeout(() => this.copiedIndex.set(null), 1500);
    });
  }

  private addBotMessage(text: string, error = false) {
    this.messages.update((m) => [...m, { role: 'bot', text, time: new Date(), error }]);
    this.loading.set(false);
    this.scrollDown();
  }

  private scrollDown() {
    setTimeout(() => {
      const box = this.messagesBox()?.nativeElement;
      if (box) box.scrollTop = box.scrollHeight;
    });
  }
}
