import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/app_style.dart';
import '../domain/service.dart';
import 'service_providers.dart';

class ServiceFormScreen extends ConsumerStatefulWidget {
  const ServiceFormScreen({this.service, super.key});

  final Service? service;

  @override
  ConsumerState<ServiceFormScreen> createState() => _ServiceFormScreenState();
}

class _ServiceFormScreenState extends ConsumerState<ServiceFormScreen> {
  final formKey = GlobalKey<FormState>();
  late final name = TextEditingController(text: widget.service?.name ?? '');
  late final description = TextEditingController(
    text: widget.service?.description ?? '',
  );
  late final price = TextEditingController(
    text: widget.service?.price.toStringAsFixed(0) ?? '',
  );
  bool saving = false;

  @override
  void dispose() {
    name.dispose();
    description.dispose();
    price.dispose();
    super.dispose();
  }

  Future<void> save() async {
    if (!formKey.currentState!.validate() || saving) return;
    setState(() => saving = true);
    try {
      final repository = ref.read(serviceRepositoryProvider);
      final amount = double.parse(price.text.trim());
      if (widget.service case final Service service) {
        await repository.update(
          service.id,
          name: name.text.trim(),
          description: description.text.trim(),
          price: amount,
        );
      } else {
        await repository.create(
          name: name.text.trim(),
          description: description.text.trim(),
          price: amount,
        );
      }
      await ref.read(bridgeProvider).serviceChanged();
      if (mounted) Navigator.pop(context, true);
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Could not save service: $error')),
        );
      }
    } finally {
      if (mounted) setState(() => saving = false);
    }
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(
      title: Text(widget.service == null ? 'Add service' : 'Edit service'),
    ),
    body: AppBackground(
      child: Form(
        key: formKey,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            TextFormField(
              controller: name,
              decoration: const InputDecoration(labelText: 'Name'),
              validator: (value) =>
                  value == null || value.trim().isEmpty ? 'Enter a name' : null,
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: description,
              decoration: const InputDecoration(labelText: 'Description'),
              maxLines: 3,
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: price,
              decoration: const InputDecoration(labelText: 'Price'),
              keyboardType: const TextInputType.numberWithOptions(
                decimal: true,
              ),
              validator: (value) {
                final amount = double.tryParse(value ?? '');
                return amount == null || amount < 0
                    ? 'Enter a valid price'
                    : null;
              },
            ),
            const SizedBox(height: 24),
            FilledButton(
              onPressed: saving ? null : save,
              child: Text(saving ? 'Saving…' : 'Save service'),
            ),
          ],
        ),
      ),
    ),
  );
}
