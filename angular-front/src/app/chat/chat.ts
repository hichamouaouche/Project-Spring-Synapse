import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { ChatService } from '../services/chat.service';
import { httpErrorMessage } from '../utils/http-error';

interface ChatMessage {
  role: 'user' | 'bot';
  text: string;
  error?: boolean;
}

@Component({
  selector: 'app-chat',
  templateUrl: './chat.html',
  styleUrl: './chat.css',
})
export class Chat {
  private chatService = inject(ChatService);
  private messagesBox = viewChild<ElementRef<HTMLDivElement>>('messagesBox');

  protected readonly suggestions = [
    'Liste tous les clients',
    'Quels sont les comptes du client 1 ?',
    'Quel est le solde total des comptes épargne ?',
    'Crée un client nommé Sara avec l’email sara@gmail.com',
  ];

  protected readonly messages = signal<ChatMessage[]>([
    { role: 'bot', text: 'Bonjour ! Je suis l’assistant E-Bank. Posez-moi une question sur les clients ou les comptes.' },
  ]);
  protected readonly question = signal('');
  protected readonly loading = signal(false);

  send(text = this.question()) {
    const query = text.trim();
    if (!query || this.loading()) return;
    this.messages.update((m) => [...m, { role: 'user', text: query }]);
    this.question.set('');
    this.loading.set(true);
    this.scrollDown();

    // ebank-bot (via la gateway) : le LLM appelle les outils MCP de customer-service et ebank-service
    this.chatService.ask(query).subscribe({
      next: (answer) => this.addBotMessage({ role: 'bot', text: answer || '(réponse vide)' }),
      error: (err) => this.addBotMessage({ role: 'bot', text: httpErrorMessage(err), error: true }),
    });
  }

  private addBotMessage(message: ChatMessage) {
    this.messages.update((m) => [...m, message]);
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
