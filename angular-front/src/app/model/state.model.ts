export enum RequestStatus {
  SUCCESS = 0,
  ERROR = 1,
  LOADING = 2,
}

// État générique d'une requête : chargement / succès (avec data) / erreur (avec message)
export interface DataState<T> {
  status: RequestStatus;
  data?: T;
  errorMessage?: string;
}
