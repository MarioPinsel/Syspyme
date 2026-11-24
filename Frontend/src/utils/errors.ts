import axios from "axios";
import type { ApiErrorBody } from "../types/api";

export function getApiErrorMessage(error: unknown, fallback: string): string {
  if (axios.isAxiosError<ApiErrorBody>(error)) {
    const data = error.response?.data;
    if (typeof data === "string") return data;
    return data?.errors?.[0]?.msg || data?.message || data?.error || fallback;
  }
  if (error instanceof Error && error.message) return error.message;
  return fallback;
}
