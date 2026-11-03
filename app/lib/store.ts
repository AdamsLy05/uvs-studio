"use client";

export type Project = {
  id: string;
  createdAt: number;
  idea: string;
  durationSec: number;
  aspectRatio: string;
  platform: string;
  uvs: unknown;
  valid: boolean;
};

export const DRAFT_KEY = "uvs-studio:draft:v2";

const DB = "uvs-studio";
const STORE = "projects";

function open(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB, 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE)) {
        db.createObjectStore(STORE, { keyPath: "id" });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

async function tx<T>(mode: IDBTransactionMode, run: (s: IDBObjectStore) => IDBRequest<T>): Promise<T> {
  const db = await open();
  return new Promise<T>((resolve, reject) => {
    const t = db.transaction(STORE, mode);
    const req = run(t.objectStore(STORE));
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
    t.oncomplete = () => db.close();
  });
}

export async function listProjects(): Promise<Project[]> {
  const all = await tx<Project[]>("readonly", (s) => s.getAll() as IDBRequest<Project[]>);
  return all.sort((a, b) => b.createdAt - a.createdAt);
}

export async function saveProject(p: Project): Promise<void> {
  await tx("readwrite", (s) => s.put(p) as IDBRequest<IDBValidKey>);
}

export async function deleteProject(id: string): Promise<void> {
  await tx("readwrite", (s) => s.delete(id) as IDBRequest<undefined>);
}
