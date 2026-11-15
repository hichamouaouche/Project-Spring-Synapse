import { Pipe, PipeTransform } from '@angular/core';
import { marked } from 'marked';

// Convertit le Markdown renvoyé par le LLM (tableaux, gras, listes...) en HTML.
// Le HTML produit est injecté via [innerHTML] : Angular le nettoie (sanitize) automatiquement.
@Pipe({ name: 'markdown' })
export class MarkdownPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    if (!value) return '';
    return marked.parse(value, { async: false, gfm: true, breaks: true }) as string;
  }
}
