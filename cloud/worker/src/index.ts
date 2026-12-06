import { WorkspaceHubDO } from "@kumepo/durable-objects";
import { createWorkerApp } from "./app.js";

const app = createWorkerApp();

export { createWorkerApp, WorkspaceHubDO };
export default app;
