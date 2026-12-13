import { buildApp } from './app.js';
import { loadConfig, redactDatabaseUrl } from './config/env.js';
async function start() {
    const config = loadConfig();
    const { app, db, logger } = buildApp({ config });
    const dbStatus = await db.checkHealth();
    if (config.database.required && dbStatus.status !== 'connected') {
        logger.error('startup_aborted_database_unreachable', {
            databaseUrl: redactDatabaseUrl(config.database.url),
            status: dbStatus.status,
        });
        await app.close();
        process.exit(1);
    }
    let shuttingDown = false;
    const shutdown = async (signal) => {
        if (shuttingDown)
            return;
        shuttingDown = true;
        logger.info('server_shutting_down', { signal });
        try {
            await app.close();
            process.exit(0);
        }
        catch (err) {
            logger.error('server_shutdown_error', {
                message: err instanceof Error ? err.message : 'Unknown error',
            });
            process.exit(1);
        }
    };
    process.on('SIGINT', () => void shutdown('SIGINT'));
    process.on('SIGTERM', () => void shutdown('SIGTERM'));
    await app.listen({
        host: config.host,
        port: config.port,
    });
    logger.info('amal_backend_started', {
        environment: config.nodeEnv,
        host: config.host,
        port: config.port,
        databaseStatus: dbStatus.status,
        databaseTarget: redactDatabaseUrl(config.database.url),
    });
}
start().catch((err) => {
    console.error(JSON.stringify({
        timestamp: new Date().toISOString(),
        level: 'fatal',
        service: 'amal-backend',
        message: err instanceof Error ? err.message : 'Fatal startup error',
    }));
    process.exit(1);
});
//# sourceMappingURL=index.js.map