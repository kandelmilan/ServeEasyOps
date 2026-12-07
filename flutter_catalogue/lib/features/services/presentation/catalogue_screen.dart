import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/app_style.dart';
import '../../../core/native_bridge.dart';
import '../domain/service.dart';
import 'service_form_screen.dart';
import 'service_providers.dart';

final hostStatusProvider = StreamProvider<HostStatus>((ref) {
  ref.watch(sessionProvider);
  return ref.watch(bridgeProvider).watchHostStatus();
});

class CatalogueScreen extends ConsumerStatefulWidget {
  const CatalogueScreen({super.key});

  @override
  ConsumerState<CatalogueScreen> createState() => _CatalogueScreenState();
}

class _CatalogueScreenState extends ConsumerState<CatalogueScreen> {
  String query = '';
  int page = 1;
  String? selectedServiceId;

  @override
  Widget build(BuildContext context) {
    final session = ref.watch(sessionProvider)!;
    final result = ref.watch(servicesProvider((query, page)));
    final hostStatus = ref.watch(hostStatusProvider).value;
    return Scaffold(
      appBar: AppBar(title: const Text('Services')),
      floatingActionButton: session.role == 'ADMIN'
          ? FloatingActionButton.extended(
              onPressed: () async {
                final saved = await Navigator.push<bool>(
                  context,
                  MaterialPageRoute(builder: (_) => const ServiceFormScreen()),
                );
                if (saved == true) {
                  ref.invalidate(servicesProvider((query, page)));
                }
              },
              label: const Text('Add service'),
              icon: const Icon(Icons.add),
            )
          : null,
      body: AppBackground(
        child: selectedServiceId == null
            ? Column(
                children: [
                  Padding(
                    padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
                    child: TextField(
                      decoration: const InputDecoration(
                        labelText: 'Search services',
                        prefixIcon: Icon(Icons.search),
                      ),
                      onChanged: (value) => setState(() {
                        query = value.trim();
                        page = 1;
                      }),
                    ),
                  ),
                  if (hostStatus?.connected == false)
                    const Padding(
                      padding: EdgeInsets.symmetric(horizontal: 16),
                      child: Text(
                        'Device is offline. Service changes need a connection.',
                      ),
                    ),
                  if ((hostStatus?.pending ?? 0) > 0)
                    Padding(
                      padding: const EdgeInsets.symmetric(horizontal: 16),
                      child: Text(
                        '${hostStatus!.pending} booking changes waiting to sync',
                      ),
                    ),
                  Expanded(
                    child: result.when(
                      loading: () =>
                          const Center(child: CircularProgressIndicator()),
                      error: (error, _) => Center(
                        child: Column(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Text('Could not load services: $error'),
                            TextButton(
                              onPressed: () => ref.invalidate(
                                servicesProvider((query, page)),
                              ),
                              child: const Text('Retry'),
                            ),
                          ],
                        ),
                      ),
                      data: (data) => data.items.isEmpty
                          ? const Center(child: Text('No services found'))
                          : RefreshIndicator(
                              onRefresh: () async {
                                ref.invalidate(servicesProvider((query, page)));
                              },
                              child: ListView.builder(
                                itemCount: data.items.length,
                                itemBuilder: (context, index) {
                                  final service = data.items[index];
                                  return Padding(
                                    padding: const EdgeInsets.fromLTRB(
                                      16,
                                      0,
                                      16,
                                      10,
                                    ),
                                    child: Card(
                                      child: ListTile(
                                        contentPadding:
                                            const EdgeInsets.symmetric(
                                              horizontal: 16,
                                              vertical: 8,
                                            ),
                                        title: Text(
                                          service.name,
                                          style: Theme.of(context)
                                              .textTheme
                                              .titleMedium,
                                        ),
                                        subtitle: Padding(
                                          padding: const EdgeInsets.only(
                                            top: 6,
                                          ),
                                          child: Text(
                                            'Price ${service.price.toStringAsFixed(0)}',
                                          ),
                                        ),
                                        trailing: Column(
                                          mainAxisSize: MainAxisSize.min,
                                          children: [
                                            Icon(
                                              Icons.chevron_right,
                                              color: Theme.of(context)
                                                  .colorScheme
                                                  .primary,
                                            ),
                                            Text(
                                              service.active
                                                  ? 'Active'
                                                  : 'Inactive',
                                              style: Theme.of(context)
                                                  .textTheme
                                                  .labelSmall,
                                            ),
                                          ],
                                        ),
                                        onTap: () async {
                                          setState(
                                            () =>
                                                selectedServiceId = service.id,
                                          );
                                        },
                                      ),
                                    ),
                                  );
                                },
                              ),
                            ),
                    ),
                  ),
                  if (result.value case final ServicePage data
                      when data.totalPages > 1)
                    Row(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        IconButton(
                          onPressed: page > 1
                              ? () => setState(() => page--)
                              : null,
                          icon: const Icon(Icons.chevron_left),
                        ),
                        Text('$page of ${data.totalPages}'),
                        IconButton(
                          onPressed: page < data.totalPages
                              ? () => setState(() => page++)
                              : null,
                          icon: const Icon(Icons.chevron_right),
                        ),
                      ],
                    ),
                ],
              )
            : ServiceDetailInline(
                id: selectedServiceId!,
                onBack: () => setState(() => selectedServiceId = null),
              ),
      ),
    );
  }
}

class ServiceDetailInline extends ConsumerWidget {
  const ServiceDetailInline({
    required this.id,
    required this.onBack,
    super.key,
  });

  final String id;
  final VoidCallback onBack;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final service = ref.watch(serviceProvider(id));
    final isAdmin = ref.watch(sessionProvider)?.role == 'ADMIN';
    return service.when(
      loading: () => const Center(child: CircularProgressIndicator()),
      error: (error, _) => Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text('Could not load service: $error'),
            TextButton(
              onPressed: () => ref.invalidate(serviceProvider(id)),
              child: const Text('Retry'),
            ),
          ],
        ),
      ),
      data: (item) => ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Row(
            children: [
              IconButton(onPressed: onBack, icon: const Icon(Icons.arrow_back)),
              Text(
                'Service detail',
                style: Theme.of(context).textTheme.titleLarge,
              ),
            ],
          ),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    item.name,
                    style: Theme.of(context).textTheme.headlineMedium,
                  ),
                  const SizedBox(height: 12),
                  Text(
                    item.description.isEmpty
                        ? 'No description'
                        : item.description,
                  ),
                  const SizedBox(height: 12),
                  Text('Price: ${item.price.toStringAsFixed(0)}'),
                  Text(item.active ? 'Active' : 'Inactive'),
                  const SizedBox(height: 24),
                  if (isAdmin) ...[
                    FilledButton(
                      onPressed: () async {
                        final saved = await Navigator.push<bool>(
                          context,
                          MaterialPageRoute(
                            builder: (_) => ServiceFormScreen(service: item),
                          ),
                        );
                        if (saved == true) {
                          ref.invalidate(serviceProvider(id));
                        }
                      },
                      child: const Text('Edit service'),
                    ),
                    OutlinedButton(
                      onPressed: () async {
                        try {
                          await ref
                              .read(serviceRepositoryProvider)
                              .setActive(id, !item.active);
                          await ref.read(bridgeProvider).serviceChanged();
                          ref.invalidate(serviceProvider(id));
                        } catch (error) {
                          if (context.mounted) {
                            ScaffoldMessenger.of(context).showSnackBar(
                              SnackBar(
                                content: Text(
                                  'Could not update service: $error',
                                ),
                              ),
                            );
                          }
                        }
                      },
                      child: Text(item.active ? 'Deactivate' : 'Activate'),
                    ),
                  ],
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
