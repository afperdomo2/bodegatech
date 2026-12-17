import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { RuntimeConfigService } from '../config/runtime-config.service';

@Injectable({
  providedIn: 'root',
})
export class ApiService {
  private http = inject(HttpClient);
  private config = inject(RuntimeConfigService);

  get<T>(endpoint: string) {
    return this.http.get<T>(`${this.config.apiUrl()}${endpoint}`);
  }

  post<T, B = unknown>(endpoint: string, body: B, headers?: Record<string, string>) {
    return this.http.post<T>(
      `${this.config.apiUrl()}${endpoint}`,
      body,
      headers ? { headers } : {},
    );
  }

  put<T, B = unknown>(endpoint: string, body: B) {
    return this.http.put<T>(`${this.config.apiUrl()}${endpoint}`, body);
  }

  patch<T, B = unknown>(endpoint: string, body: B) {
    return this.http.patch<T>(`${this.config.apiUrl()}${endpoint}`, body);
  }

  delete<T>(endpoint: string) {
    return this.http.delete<T>(`${this.config.apiUrl()}${endpoint}`);
  }
}
